package com.thc.consultation.dto;

import java.time.Instant;
import java.util.Map;

public record SignalMessage(
        String type,
        Long senderUserId,
        String senderName,
        String senderRole,
        Map<String, Object> payload,
        Instant timestamp
) {
}
