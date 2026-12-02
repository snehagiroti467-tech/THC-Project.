package com.thc.billing.dto;

import com.thc.billing.Payment;
import com.thc.billing.PaymentMethod;
import com.thc.billing.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

public record PaymentDto(
        String id,
        String appointmentId,
        String appointmentCode,
        String patientId,
        String patientName,
        String doctorName,
        String doctorSpecialization,
        LocalDateTime scheduledStart,
        String invoiceNumber,
        BigDecimal baseFee,
        BigDecimal taxAmount,
        BigDecimal serviceCharge,
        BigDecimal totalAmount,
        String currency,
        PaymentMethod paymentMethod,
        String maskedPaymentAccount,
        String transactionRefId,
        PaymentStatus status,
        String failureReason,
        Instant paidAt,
        Instant refundedAt,
        Instant createdAt
) {
    public static PaymentDto from(Payment p) {
        return new PaymentDto(
                p.getId(),
                p.getAppointmentId(),
                p.getAppointmentCode(),
                p.getPatientId(),
                p.getPatientName(),
                p.getDoctorName(),
                p.getDoctorSpecialization(),
                p.getScheduledStart(),
                p.getInvoiceNumber(),
                p.getBaseFee(),
                p.getTaxAmount(),
                p.getServiceCharge(),
                p.getTotalAmount(),
                p.getCurrency(),
                p.getPaymentMethod(),
                p.getMaskedPaymentAccount(),
                p.getTransactionRefId(),
                p.getStatus(),
                p.getFailureReason(),
                p.getPaidAt(),
                p.getRefundedAt(),
                p.getCreatedAt()
        );
    }
}
