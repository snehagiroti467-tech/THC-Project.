package com.thc.admin.dto;

import com.thc.doctor.VerificationStatus;
import jakarta.validation.constraints.NotNull;

public record VerifyDoctorRequest(
        @NotNull(message = "Verification status is required")
        VerificationStatus status
) {
}
