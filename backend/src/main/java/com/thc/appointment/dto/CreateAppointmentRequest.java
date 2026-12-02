package com.thc.appointment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record CreateAppointmentRequest(
        @NotNull(message = "Doctor ID is required")
        String doctorId,

        String slotId,

        LocalDateTime scheduledStart,
        LocalDateTime scheduledEnd,

        @NotBlank(message = "Reason for visit is required")
        @Size(max = 500, message = "Reason must not exceed 500 characters")
        String reasonForVisit
) {
}
