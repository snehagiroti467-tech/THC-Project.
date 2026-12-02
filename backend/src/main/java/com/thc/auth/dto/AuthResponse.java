package com.thc.auth.dto;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresInMs,
        UserSummaryDto user
) {
}
