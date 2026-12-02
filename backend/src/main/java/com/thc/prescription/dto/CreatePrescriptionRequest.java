package com.thc.prescription.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record CreatePrescriptionRequest(
        @NotNull(message = "Appointment or consultation ID is required")
        String appointmentId,

        @NotBlank(message = "Diagnosis notes are required")
        @Size(max = 4000)
        String diagnosisNotes,

        @Size(max = 2000)
        String advice,

        LocalDate validUntil,

        @NotEmpty(message = "At least one medication entry is required")
        @Valid
        List<MedicationItemDto> medications
) {
}
