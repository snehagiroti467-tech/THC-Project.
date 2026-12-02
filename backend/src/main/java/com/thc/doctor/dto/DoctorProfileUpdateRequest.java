package com.thc.doctor.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record DoctorProfileUpdateRequest(
        @NotBlank(message = "Full name is required")
        @Size(max = 120)
        String fullName,

        @Size(max = 25)
        String phone,

        @NotBlank(message = "Specialization is required")
        @Size(max = 100)
        String specialization,

        @NotBlank(message = "Medical license ID is required")
        @Size(max = 80)
        String medicalLicenseId,

        @NotNull(message = "Consultation fee is required")
        @DecimalMin(value = "1.00", message = "Consultation fee must be greater than 0")
        BigDecimal consultationFee,

        @Min(value = 0, message = "Years of experience cannot be negative")
        @Max(value = 80)
        int yearsExperience,

        @Size(max = 255)
        String qualifications,

        @Size(max = 2000)
        String bio
) {
}
