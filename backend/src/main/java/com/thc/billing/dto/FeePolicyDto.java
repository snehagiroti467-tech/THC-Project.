package com.thc.billing.dto;

import com.thc.admin.FeePolicy;
import java.math.BigDecimal;
import java.time.Instant;

public record FeePolicyDto(
        String id,
        String policyName,
        BigDecimal taxRatePercent,
        BigDecimal serviceChargeFlat,
        BigDecimal minConsultationFee,
        BigDecimal maxConsultationFee,
        boolean active,
        Instant updatedAt
) {
    public static FeePolicyDto from(FeePolicy policy) {
        return new FeePolicyDto(
                policy.getId(),
                policy.getPolicyName(),
                policy.getTaxRatePercent(),
                policy.getServiceChargeFlat(),
                policy.getMinConsultationFee(),
                policy.getMaxConsultationFee(),
                policy.isActive(),
                policy.getUpdatedAt()
        );
    }
}
