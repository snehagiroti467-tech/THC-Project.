package com.thc.messaging.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SendMessageRequest(
        @NotBlank(message = "Message body cannot be empty")
        @Size(max = 4000)
        String body
) {
}
