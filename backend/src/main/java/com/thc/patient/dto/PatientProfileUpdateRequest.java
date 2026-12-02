package com.thc.patient.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record PatientProfileUpdateRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 120)
        String fullName,

        @Size(max = 25)
        String phone,

        @Past(message = "Date of birth must be in the past")
        LocalDate dateOfBirth,

        @Size(max = 30)
        String gender,

        @Size(max = 10)
        String bloodGroup,

        @Size(max = 255)
        String address,

        @Size(max = 2000)
        String allergies,

        @Size(max = 4000)
        String medicalHistory,

        @Size(max = 120)
        String emergencyContactName,

        @Size(max = 25)
        String emergencyContactPhone,

        @Size(max = 60)
        String emergencyContactRelation
) {
}
