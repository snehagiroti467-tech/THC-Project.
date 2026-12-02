package com.thc.auth.dto;

import com.thc.security.Role;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record RegisterRequest(
        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Please enter a valid email address")
        String email,

        @NotBlank(message = "Password is required")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,}$",
                message = "Password must be at least 8 characters and include uppercase, lowercase, and a number"
        )
        String password,

        @Size(max = 25, message = "Phone number must not exceed 25 characters")
        String phone,

        @NotNull(message = "Role selection is required")
        Role role,

        // Optional doctor registration attributes (can also be configured in FR-2.2 Doctor Profile Setup)
        String specialization,
        String medicalLicenseId,
        @DecimalMin(value = "0.01", message = "Consultation fee must be greater than 0")
        BigDecimal consultationFee,
        Integer yearsExperience,
        String qualifications,
        String bio
) {
}
