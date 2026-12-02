package com.thc.patient;

import com.thc.appointment.AppointmentRepository;
import com.thc.audit.AuditService;
import com.thc.exception.ForbiddenException;
import com.thc.exception.ResourceNotFoundException;
import com.thc.patient.dto.PatientDto;
import com.thc.patient.dto.PatientProfileUpdateRequest;
import com.thc.security.CustomUserDetails;
import com.thc.security.Role;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PatientService {

    private final PatientRepository patientRepository;
    private final AppointmentRepository appointmentRepository;
    private final AuditService auditService;

    public PatientService(
            PatientRepository patientRepository,
            AppointmentRepository appointmentRepository,
            AuditService auditService) {
        this.patientRepository = patientRepository;
        this.appointmentRepository = appointmentRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PatientDto getMyProfile(Long userId) {
        Patient patient = patientRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found"));
        return PatientDto.from(patient);
    }

    @Transactional
    public PatientDto updateMyProfile(Long userId, PatientProfileUpdateRequest req) {
        Patient patient = patientRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient profile not found"));

        patient.getUser().setFullName(req.fullName().trim());
        patient.getUser().setPhone(req.phone() == null ? null : req.phone().trim());
        patient.setDateOfBirth(req.dateOfBirth());
        patient.setGender(req.gender());
        patient.setBloodGroup(req.bloodGroup());
        patient.setAddress(req.address());
        patient.setAllergies(req.allergies());
        patient.setMedicalHistory(req.medicalHistory());
        patient.setEmergencyContactName(req.emergencyContactName());
        patient.setEmergencyContactPhone(req.emergencyContactPhone());
        patient.setEmergencyContactRelation(req.emergencyContactRelation());

        Patient saved = patientRepository.save(patient);
        auditService.record(userId, saved.getUser().getEmail(), "PATIENT_PROFILE_UPDATED", "PATIENT",
                String.valueOf(saved.getId()), "Updated health demographics & emergency contact");
        return PatientDto.from(saved);
    }

    @Transactional(readOnly = true)
    public PatientDto getPatientProfileForAuthorizedUser(Long patientId, CustomUserDetails caller) {
        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient not found"));
        if (caller.getRole() == Role.ADMIN) {
            return PatientDto.from(patient);
        }
        if (caller.getRole() == Role.DOCTOR
                && appointmentRepository.existsByDoctorUserIdAndPatientId(caller.getUserId(), patientId)) {
            return PatientDto.from(patient);
        }
        if (patient.getUser().getId().equals(caller.getUserId())) {
            return PatientDto.from(patient);
        }
        throw new ForbiddenException("Access denied to patient medical profile");
    }
}
