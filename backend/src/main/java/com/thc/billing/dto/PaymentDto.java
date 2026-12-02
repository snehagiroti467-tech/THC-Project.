package com.thc.billing.dto;

import com.thc.billing.Payment;
import com.thc.billing.PaymentMethod;
import com.thc.billing.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

public record PaymentDto(
        Long id,
        Long appointmentId,
        String appointmentCode,
        Long patientId,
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
        var appt = p.getAppointment();
        return new PaymentDto(
                p.getId(),
                appt.getId(),
                appt.getAppointmentCode(),
                p.getPatient().getId(),
                p.getPatient().getUser().getFullName(),
                appt.getDoctor().getUser().getFullName(),
                appt.getDoctor().getSpecialization(),
                appt.getScheduledStart(),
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
