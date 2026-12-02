package com.thc.consultation.dto;

import jakarta.validation.constraints.Size;

public record CompleteConsultationRequest(
        @Size(max = 4000)
        String clinicalNotes
) {
}
