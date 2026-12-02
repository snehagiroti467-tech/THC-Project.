package com.thc.billing.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record UpdateFeePolicyRequest(
        @NotBlank(message = "Policy name is required")
        String policyName,

        @NotNull
        @DecimalMin(value = "0.00")
        @DecimalMax(value = "30.00")
        BigDecimal taxRatePercent,

        @NotNull
        @DecimalMin(value = "0.00")
        BigDecimal serviceChargeFlat,

        @NotNull
        @DecimalMin(value = "1.00")
        BigDecimal minConsultationFee,

        @NotNull
        @DecimalMin(value = "1.00")
        BigDecimal maxConsultationFee
) {
}
