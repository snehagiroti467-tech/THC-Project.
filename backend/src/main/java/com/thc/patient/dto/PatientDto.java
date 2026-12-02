package com.thc.patient.dto;

import com.thc.patient.Patient;
import java.time.LocalDate;

public record PatientDto(
        Long id,
        Long userId,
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
                patient.getUser().getId(),
                patient.getUser().getFullName(),
                patient.getUser().getEmail(),
                patient.getUser().getPhone(),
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
