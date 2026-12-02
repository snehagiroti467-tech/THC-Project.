package com.thc.prescription.dto;

import com.thc.prescription.PrescriptionMedication;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record MedicationItemDto(
        @NotBlank(message = "Drug name is required")
        @Size(max = 150)
        String drugName,

        @NotBlank(message = "Dosage is required")
        @Size(max = 80)
        String dosage,

        @NotBlank(message = "Frequency is required")
        @Size(max = 80)
        String frequency,

        @NotBlank(message = "Duration is required")
        @Size(max = 80)
        String duration,

        @Size(max = 255)
        String instructions
) {
    public static MedicationItemDto from(PrescriptionMedication m) {
        return new MedicationItemDto(
                m.getDrugName(),
                m.getDosage(),
                m.getFrequency(),
                m.getDuration(),
                m.getInstructions()
        );
    }
}
