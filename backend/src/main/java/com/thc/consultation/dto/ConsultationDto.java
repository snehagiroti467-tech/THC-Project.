package com.thc.consultation.dto;

import com.thc.consultation.Consultation;
import com.thc.consultation.ConsultationStatus;

import java.time.Instant;
import java.time.LocalDateTime;

public record ConsultationDto(
        String id,
        String appointmentId,
        String appointmentCode,
        String patientId,
        String patientUserId,
        String patientName,
        String doctorId,
        String doctorUserId,
        String doctorName,
        String doctorSpecialization,
        String roomToken,
        ConsultationStatus status,
        LocalDateTime scheduledStart,
        LocalDateTime scheduledEnd,
        String reasonForVisit,
        Instant startedAt,
        Instant endedAt,
        long durationSeconds,
        String clinicalNotes
) {
    public static ConsultationDto from(Consultation c) {
        return new ConsultationDto(
                c.getId(),
                c.getAppointmentId(),
                c.getAppointmentCode(),
                c.getPatientId(),
                c.getPatientUserId(),
                c.getPatientName(),
                c.getDoctorId(),
                c.getDoctorUserId(),
                c.getDoctorName(),
                c.getDoctorSpecialization(),
                c.getRoomToken(),
                c.getStatus(),
                c.getScheduledStart(),
                c.getScheduledEnd(),
                c.getReasonForVisit(),
                c.getStartedAt(),
                c.getEndedAt(),
                c.getDurationSeconds(),
                c.getClinicalNotes()
        );
    }
}
