package com.thc.admin;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.Instant;

@Document(collection = "fee_policies")
public class FeePolicy {

    @Id
    private String id;

    @Indexed(unique = true)
    private String policyName;

    private BigDecimal taxRatePercent = new BigDecimal("5.00");
    private BigDecimal serviceChargeFlat = new BigDecimal("25.00");
    private BigDecimal minConsultationFee = new BigDecimal("100.00");
    private BigDecimal maxConsultationFee = new BigDecimal("10000.00");
    private boolean active = true;
    private String updatedByUserId;
    private Instant updatedAt = Instant.now();

    public String getId() {
        return id;
    }

    public String getPolicyName() {
        return policyName;
    }

    public void setPolicyName(String policyName) {
        this.policyName = policyName;
    }

    public BigDecimal getTaxRatePercent() {
        return taxRatePercent;
    }

    public void setTaxRatePercent(BigDecimal taxRatePercent) {
        this.taxRatePercent = taxRatePercent;
    }

    public BigDecimal getServiceChargeFlat() {
        return serviceChargeFlat;
    }

    public void setServiceChargeFlat(BigDecimal serviceChargeFlat) {
        this.serviceChargeFlat = serviceChargeFlat;
    }

    public BigDecimal getMinConsultationFee() {
        return minConsultationFee;
    }

    public void setMinConsultationFee(BigDecimal minConsultationFee) {
        this.minConsultationFee = minConsultationFee;
    }

    public BigDecimal getMaxConsultationFee() {
        return maxConsultationFee;
    }

    public void setMaxConsultationFee(BigDecimal maxConsultationFee) {
        this.maxConsultationFee = maxConsultationFee;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getUpdatedByUserId() {
        return updatedByUserId;
    }

    public void setUpdatedByUserId(String updatedByUserId) {
        this.updatedByUserId = updatedByUserId;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
