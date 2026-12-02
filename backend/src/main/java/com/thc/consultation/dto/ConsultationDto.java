package com.thc.consultation.dto;

import com.thc.consultation.Consultation;
import com.thc.consultation.ConsultationStatus;

import java.time.Instant;
import java.time.LocalDateTime;

public record ConsultationDto(
        Long id,
        Long appointmentId,
        String appointmentCode,
        Long patientId,
        Long patientUserId,
        String patientName,
        Long doctorId,
        Long doctorUserId,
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
        var a = c.getAppointment();
        return new ConsultationDto(
                c.getId(),
                a.getId(),
                a.getAppointmentCode(),
                a.getPatient().getId(),
                a.getPatient().getUser().getId(),
                a.getPatient().getUser().getFullName(),
                a.getDoctor().getId(),
                a.getDoctor().getUser().getId(),
                a.getDoctor().getUser().getFullName(),
                a.getDoctor().getSpecialization(),
                c.getRoomToken(),
                c.getStatus(),
                a.getScheduledStart(),
                a.getScheduledEnd(),
                a.getReasonForVisit(),
                c.getStartedAt(),
                c.getEndedAt(),
                c.getDurationSeconds(),
                c.getClinicalNotes()
        );
    }
}
