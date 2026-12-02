package com.thc.prescription.dto;

import com.thc.prescription.Prescription;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record PrescriptionDto(
        String id,
        String prescriptionNumber,
        String consultationId,
        String appointmentId,
        String appointmentCode,
        String doctorId,
        String doctorName,
        String doctorSpecialization,
        String medicalLicenseId,
        String patientId,
        String patientName,
        String patientEmail,
        String diagnosisNotes,
        String advice,
        LocalDate validUntil,
        Instant issuedAt,
        List<MedicationItemDto> medications
) {
    public static PrescriptionDto from(Prescription rx) {
        return new PrescriptionDto(
                rx.getId(),
                rx.getPrescriptionNumber(),
                rx.getConsultationId(),
                rx.getAppointmentId(),
                rx.getAppointmentCode(),
                rx.getDoctorId(),
                rx.getDoctorName(),
                rx.getDoctorSpecialization(),
                rx.getMedicalLicenseId(),
                rx.getPatientId(),
                rx.getPatientName(),
                rx.getPatientEmail(),
                rx.getDiagnosisNotes(),
                rx.getAdvice(),
                rx.getValidUntil(),
                rx.getIssuedAt(),
                rx.getMedications().stream().map(MedicationItemDto::from).toList()
        );
    }
}
