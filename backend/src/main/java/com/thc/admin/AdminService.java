package com.thc.admin;

import com.thc.admin.dto.AdminOverviewDto;
import com.thc.admin.dto.AuditLogDto;
import com.thc.appointment.AppointmentRepository;
import com.thc.audit.AuditService;
import com.thc.auth.AuthService;
import com.thc.auth.dto.UserSummaryDto;
import com.thc.billing.BillingService;
import com.thc.billing.Payment;
import com.thc.billing.PaymentRepository;
import com.thc.billing.PaymentStatus;
import com.thc.billing.dto.FeePolicyDto;
import com.thc.billing.dto.PaymentDto;
import com.thc.billing.dto.UpdateFeePolicyRequest;
import com.thc.doctor.Doctor;
import com.thc.doctor.DoctorRepository;
import com.thc.doctor.VerificationStatus;
import com.thc.doctor.dto.DoctorDto;
import com.thc.exception.BadRequestException;
import com.thc.exception.ResourceNotFoundException;
import com.thc.patient.PatientRepository;
import com.thc.security.CustomUserDetails;
import com.thc.security.Role;
import com.thc.user.User;
import com.thc.user.UserRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;
    private final AppointmentRepository appointmentRepository;
    private final PaymentRepository paymentRepository;
    private final FeePolicyRepository feePolicyRepository;
    private final BillingService billingService;
    private final AuthService authService;
    private final AuditService auditService;

    public AdminService(
            UserRepository userRepository,
            DoctorRepository doctorRepository,
            PatientRepository patientRepository,
            AppointmentRepository appointmentRepository,
            PaymentRepository paymentRepository,
            FeePolicyRepository feePolicyRepository,
            BillingService billingService,
            AuthService authService,
            AuditService auditService) {
        this.userRepository = userRepository;
        this.doctorRepository = doctorRepository;
        this.patientRepository = patientRepository;
        this.appointmentRepository = appointmentRepository;
        this.paymentRepository = paymentRepository;
        this.feePolicyRepository = feePolicyRepository;
        this.billingService = billingService;
        this.authService = authService;
        this.auditService = auditService;
    }

    public AdminOverviewDto getOverview() {
        BigDecimal paidRevenue = paymentRepository.findByStatus(PaymentStatus.PAID)
                .stream()
                .map(Payment::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new AdminOverviewDto(
                userRepository.count(),
                doctorRepository.count(),
                doctorRepository.countByVerificationStatus(VerificationStatus.VERIFIED),
                doctorRepository.countByVerificationStatus(VerificationStatus.PENDING),
                patientRepository.count(),
                appointmentRepository.count(),
                paidRevenue,
                auditService.recentLogs().stream().limit(20).map(AuditLogDto::from).toList()
        );
    }

    public List<UserSummaryDto> listUsers() {
        return userRepository.findAll().stream().map(authService::toUserSummary).toList();
    }

    public UserSummaryDto setUserActive(String userId, boolean active, CustomUserDetails admin) {
        if (userId.equals(admin.getUserId()) && !active) {
            throw new BadRequestException("Administrators cannot deactivate their own active account");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        user.setActive(active);
        user.setUpdatedAt(Instant.now());
        User saved = userRepository.save(user);
        if (saved.getRole() == Role.DOCTOR) {
            doctorRepository.findByUserId(userId).ifPresent(doc -> {
                doc.setUserActive(active);
                doc.setUpdatedAt(Instant.now());
                doctorRepository.save(doc);
            });
        }
        auditService.record(admin.getUserId(), admin.getUsername(),
                active ? "USER_ACTIVATED" : "USER_DEACTIVATED", "USER", userId,
                saved.getEmail());
        return authService.toUserSummary(saved);
    }

    public List<DoctorDto> listAllDoctors() {
        return doctorRepository.findAll().stream().map(DoctorDto::from).toList();
    }

    public DoctorDto updateDoctorVerification(String doctorId, VerificationStatus status, CustomUserDetails admin) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        doctor.setVerificationStatus(status);
        doctor.setUpdatedAt(Instant.now());
        if (status == VerificationStatus.VERIFIED) {
            doctor.setVerifiedByUserId(admin.getUserId());
            doctor.setVerifiedAt(Instant.now());
        }
        Doctor saved = doctorRepository.save(doctor);
        auditService.record(admin.getUserId(), admin.getUsername(), "DOCTOR_VERIFICATION_UPDATED",
                "DOCTOR", doctorId, "Status set to " + status);
        return DoctorDto.from(saved);
    }

    public FeePolicyDto updateFeePolicy(UpdateFeePolicyRequest req, CustomUserDetails admin) {
        if (req.maxConsultationFee().compareTo(req.minConsultationFee()) < 0) {
            throw new BadRequestException("Maximum consultation fee must be >= minimum consultation fee");
        }
        FeePolicy policy = billingService.getOrCreateDefaultPolicy();
        policy.setPolicyName(req.policyName().trim());
        policy.setTaxRatePercent(req.taxRatePercent());
        policy.setServiceChargeFlat(req.serviceChargeFlat());
        policy.setMinConsultationFee(req.minConsultationFee());
        policy.setMaxConsultationFee(req.maxConsultationFee());
        policy.setUpdatedByUserId(admin.getUserId());
        policy.setUpdatedAt(Instant.now());
        FeePolicy saved = feePolicyRepository.save(policy);
        auditService.record(admin.getUserId(), admin.getUsername(), "FEE_POLICY_UPDATED",
                "FEE_POLICY", saved.getId(),
                "tax=" + saved.getTaxRatePercent() + "%, service=" + saved.getServiceChargeFlat());
        return FeePolicyDto.from(saved);
    }

    public List<PaymentDto> listAllPayments() {
        return paymentRepository.findAllByOrderByCreatedAtDesc().stream().map(PaymentDto::from).toList();
    }

    public List<AuditLogDto> listAuditLogs() {
        return auditService.recentLogs().stream().map(AuditLogDto::from).toList();
    }

    public String exportAuditLogsCsv() {
        return auditService.exportCsv();
    }
}
