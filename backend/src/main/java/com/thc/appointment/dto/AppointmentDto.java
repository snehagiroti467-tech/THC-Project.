package com.thc.appointment.dto;

import com.thc.appointment.Appointment;
import com.thc.appointment.AppointmentStatus;
import com.thc.billing.Payment;
import com.thc.billing.PaymentStatus;
import com.thc.consultation.Consultation;
import com.thc.consultation.ConsultationStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

public record AppointmentDto(
        Long id,
        String appointmentCode,
        AppointmentStatus status,
        LocalDateTime scheduledStart,
        LocalDateTime scheduledEnd,
        String reasonForVisit,
        String cancellationReason,
        Long patientId,
        Long patientUserId,
        String patientName,
        String patientEmail,
        Long doctorId,
        Long doctorUserId,
        String doctorName,
        String doctorSpecialization,
        BigDecimal consultationFee,
        Long consultationId,
        String roomToken,
        ConsultationStatus consultationStatus,
        Long paymentId,
        String invoiceNumber,
        PaymentStatus paymentStatus,
        BigDecimal totalAmount,
        Instant createdAt
) {
    public static AppointmentDto from(Appointment appt, Consultation consultation, Payment payment) {
        return new AppointmentDto(
                appt.getId(),
                appt.getAppointmentCode(),
                appt.getStatus(),
                appt.getScheduledStart(),
                appt.getScheduledEnd(),
                appt.getReasonForVisit(),
                appt.getCancellationReason(),
                appt.getPatient().getId(),
                appt.getPatient().getUser().getId(),
                appt.getPatient().getUser().getFullName(),
                appt.getPatient().getUser().getEmail(),
                appt.getDoctor().getId(),
                appt.getDoctor().getUser().getId(),
                appt.getDoctor().getUser().getFullName(),
                appt.getDoctor().getSpecialization(),
                appt.getDoctor().getConsultationFee(),
                consultation != null ? consultation.getId() : null,
                consultation != null ? consultation.getRoomToken() : null,
                consultation != null ? consultation.getStatus() : null,
                payment != null ? payment.getId() : null,
                payment != null ? payment.getInvoiceNumber() : null,
                payment != null ? payment.getStatus() : null,
                payment != null ? payment.getTotalAmount() : null,
                appt.getCreatedAt()
        );
    }
}
