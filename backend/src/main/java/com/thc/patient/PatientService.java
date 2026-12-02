package com.thc.patient;

import com.thc.appointment.AppointmentRepository;
import com.thc.audit.AuditService;
import com.thc.exception.ForbiddenException;
import com.thc.exception.ResourceNotFoundException;
import com.thc.patient.dto.PatientDto;
import com.thc.patient.dto.PatientProfileUpdateRequest;
import com.thc.security.CustomUserDetails;
import com.thc.security.Role;
import com.thc.user.User;
import com.thc.user.UserRepository;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class PatientService {

    private final PatientRepository patientRepository;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final AuditService auditService;

    public PatientService(
            PatientRepository patientRepository,
            UserRepository userRepository,
            AppointmentRepository appointmentRepository,
            AuditService auditService) {
        this.patientRepository = patientRepository;
        this.userRepository = userRepository;
        this.appointmentRepository = appointmentRepository;
        this.auditService = auditService;
    }

    public PatientDto getMyProfile(String userId) {
        Patient patient = patientRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found"));
        return PatientDto.from(patient);
    }

    public PatientDto updateMyProfile(String userId, PatientProfileUpdateRequest req) {
        Patient patient = patientRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found"));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
        user.setFullName(req.fullName().trim());
        user.setPhone(req.phone() == null ? null : req.phone().trim());
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);

        patient.setFullName(user.getFullName());
        patient.setPhone(user.getPhone());
        patient.setDateOfBirth(req.dateOfBirth());
        patient.setGender(req.gender());
        patient.setBloodGroup(req.bloodGroup());
        patient.setAddress(req.address());
        patient.setAllergies(req.allergies());
        patient.setMedicalHistory(req.medicalHistory());
        patient.setEmergencyContactName(req.emergencyContactName());
        patient.setEmergencyContactPhone(req.emergencyContactPhone());
        patient.setEmergencyContactRelation(req.emergencyContactRelation());
        patient.setUpdatedAt(Instant.now());

        Patient saved = patientRepository.save(patient);
        auditService.record(userId, saved.getEmail(), "PATIENT_PROFILE_UPDATED", "PATIENT",
                saved.getId(), "Updated health demographics & emergency contact");
        return PatientDto.from(saved);
    }

    public PatientDto getPatientProfileForAuthorizedUser(String patientId, CustomUserDetails caller) {
        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));
        if (caller.getRole() == Role.ADMIN) {
            return PatientDto.from(patient);
        }
        if (caller.getRole() == Role.DOCTOR
                && appointmentRepository.existsByDoctorUserIdAndPatientId(caller.getUserId(), patientId)) {
            return PatientDto.from(patient);
        }
        if (patient.getUserId().equals(caller.getUserId())) {
            return PatientDto.from(patient);
        }
        throw new ForbiddenException("Access denied to patient medical profile");
    }
}
