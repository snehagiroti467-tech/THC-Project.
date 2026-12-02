package com.thc.patient.dto;

import com.thc.patient.Patient;
import java.time.LocalDate;

public record PatientDto(
        String id,
        String userId,
        String fullName,
        String email,
        String phone,
        LocalDate dateOfBirth,
        String gender,
        String bloodGroup,
        String address,
        String allergies,
        String medicalHistory,
        String emergencyContactName,
        String emergencyContactPhone,
        String emergencyContactRelation
) {
    public static PatientDto from(Patient patient) {
        return new PatientDto(
                patient.getId(),
                patient.getUserId(),
                patient.getFullName(),
                patient.getEmail(),
                patient.getPhone(),
                patient.getDateOfBirth(),
                patient.getGender(),
                patient.getBloodGroup(),
                patient.getAddress(),
                patient.getAllergies(),
                patient.getMedicalHistory(),
                patient.getEmergencyContactName(),
                patient.getEmergencyContactPhone(),
                patient.getEmergencyContactRelation()
        );
    }
}
