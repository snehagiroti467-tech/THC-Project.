package com.thc.admin;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "fee_policies")
public class FeePolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_name", nullable = false, unique = true, length = 100)
    private String policyName;

    @Column(name = "tax_rate_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal taxRatePercent = new BigDecimal("5.00");

    @Column(name = "service_charge_flat", nullable = false, precision = 10, scale = 2)
    private BigDecimal serviceChargeFlat = new BigDecimal("25.00");

    @Column(name = "min_consultation_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal minConsultationFee = new BigDecimal("100.00");

    @Column(name = "max_consultation_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal maxConsultationFee = new BigDecimal("10000.00");

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "updated_by_user_id")
    private Long updatedByUserId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    void onSave() {
        this.updatedAt = Instant.now();
    }

    public Long getId() {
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

    public Long getUpdatedByUserId() {
        return updatedByUserId;
    }

    public void setUpdatedByUserId(Long updatedByUserId) {
        this.updatedByUserId = updatedByUserId;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
