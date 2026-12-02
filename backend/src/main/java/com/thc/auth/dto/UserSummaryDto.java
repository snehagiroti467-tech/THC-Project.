package com.thc.auth.dto;

import com.thc.security.Role;

public record UserSummaryDto(
        String id,
        String email,
        String fullName,
        String phone,
        Role role,
        boolean active,
        String patientId,
        String doctorId
) {
}
