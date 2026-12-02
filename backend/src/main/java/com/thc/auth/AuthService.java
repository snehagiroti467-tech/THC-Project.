package com.thc.auth;

import com.thc.audit.AuditService;
import com.thc.auth.dto.AuthResponse;
import com.thc.auth.dto.LoginRequest;
import com.thc.auth.dto.RegisterRequest;
import com.thc.auth.dto.UserSummaryDto;
import com.thc.doctor.Doctor;
import com.thc.doctor.DoctorRepository;
import com.thc.doctor.VerificationStatus;
import com.thc.exception.ConflictException;
import com.thc.exception.ResourceNotFoundException;
import com.thc.patient.Patient;
import com.thc.patient.PatientRepository;
import com.thc.security.CustomUserDetails;
import com.thc.security.JwtService;
import com.thc.security.Role;
import com.thc.user.User;
import com.thc.user.UserRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AuditService auditService;

    public AuthService(
            UserRepository userRepository,
            DoctorRepository doctorRepository,
            PatientRepository patientRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            AuditService auditService) {
        this.userRepository = userRepository;
        this.doctorRepository = doctorRepository;
        this.patientRepository = patientRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.auditService = auditService;
    }

    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }

        if (request.role() == Role.DOCTOR && request.medicalLicenseId() != null && !request.medicalLicenseId().isBlank()) {
            if (doctorRepository.existsByMedicalLicenseIdIgnoreCase(request.medicalLicenseId().trim())) {
                throw new ConflictException("Medical license ID is already registered");
            }
        }

        User user = new User();
        user.setEmail(normalizedEmail);
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone() == null ? null : request.phone().trim());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(request.role());
        user.setActive(true);
        User savedUser = userRepository.save(user);

        if (request.role() == Role.PATIENT) {
            Patient patient = new Patient();
            patient.setUserId(savedUser.getId());
            patient.setFullName(savedUser.getFullName());
            patient.setEmail(savedUser.getEmail());
            patient.setPhone(savedUser.getPhone());
            patientRepository.save(patient);
        } else if (request.role() == Role.DOCTOR) {
            Doctor doctor = new Doctor();
            doctor.setUserId(savedUser.getId());
            doctor.setFullName(savedUser.getFullName());
            doctor.setEmail(savedUser.getEmail());
            doctor.setPhone(savedUser.getPhone());
            doctor.setUserActive(true);
            doctor.setSpecialization(
                    request.specialization() != null && !request.specialization().isBlank()
                            ? request.specialization().trim()
                            : "General Medicine"
            );
            doctor.setMedicalLicenseId(
                    request.medicalLicenseId() != null && !request.medicalLicenseId().isBlank()
                            ? request.medicalLicenseId().trim()
                            : "LIC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase()
            );
            doctor.setConsultationFee(
                    request.consultationFee() != null
                            ? request.consultationFee()
                            : new BigDecimal("500.00")
            );
            doctor.setYearsExperience(request.yearsExperience() != null ? Math.max(0, request.yearsExperience()) : 0);
            doctor.setQualifications(request.qualifications());
            doctor.setBio(request.bio());
            doctor.setVerificationStatus(VerificationStatus.PENDING);
            doctorRepository.save(doctor);
        }

        auditService.record(savedUser.getId(), savedUser.getEmail(), "USER_REGISTERED", "USER",
                savedUser.getId(), "Registered with role " + savedUser.getRole());

        CustomUserDetails details = new CustomUserDetails(savedUser);
        String token = jwtService.generateToken(details);
        return new AuthResponse(token, "Bearer", jwtService.getExpirationMs(), toUserSummary(savedUser));
    }

    public AuthResponse login(LoginRequest request) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().trim().toLowerCase(), request.password())
        );
        CustomUserDetails details = (CustomUserDetails) auth.getPrincipal();
        User user = userRepository.findById(details.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        String token = jwtService.generateToken(details);
        return new AuthResponse(token, "Bearer", jwtService.getExpirationMs(), toUserSummary(user));
    }

    public UserSummaryDto getCurrentUser(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return toUserSummary(user);
    }

    public UserSummaryDto toUserSummary(User user) {
        String patientId = null;
        String doctorId = null;
        if (user.getRole() == Role.PATIENT) {
            patientId = patientRepository.findByUserId(user.getId()).map(Patient::getId).orElse(null);
        } else if (user.getRole() == Role.DOCTOR) {
            doctorId = doctorRepository.findByUserId(user.getId()).map(Doctor::getId).orElse(null);
        }
        return new UserSummaryDto(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getPhone(),
                user.getRole(),
                user.isActive(),
                patientId,
                doctorId
        );
    }
}
