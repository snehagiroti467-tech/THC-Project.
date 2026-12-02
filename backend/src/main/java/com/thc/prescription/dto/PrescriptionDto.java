package com.thc.prescription.dto;

import com.thc.prescription.Prescription;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record PrescriptionDto(
        Long id,
        String prescriptionNumber,
        Long consultationId,
        Long appointmentId,
        String appointmentCode,
        Long doctorId,
        String doctorName,
        String doctorSpecialization,
        String medicalLicenseId,
        Long patientId,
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
                rx.getConsultation().getId(),
                rx.getAppointment().getId(),
                rx.getAppointment().getAppointmentCode(),
                rx.getDoctor().getId(),
                rx.getDoctor().getUser().getFullName(),
                rx.getDoctor().getSpecialization(),
                rx.getDoctor().getMedicalLicenseId(),
                rx.getPatient().getId(),
                rx.getPatient().getUser().getFullName(),
                rx.getPatient().getUser().getEmail(),
                rx.getDiagnosisNotes(),
                rx.getAdvice(),
                rx.getValidUntil(),
                rx.getIssuedAt(),
                rx.getMedications().stream().map(MedicationItemDto::from).toList()
        );
    }
}
