package com.thc.auth.dto;

import com.thc.security.Role;

public record UserSummaryDto(
        Long id,
        String email,
        String fullName,
        String phone,
        Role role,
        boolean active,
        Long patientId,
        Long doctorId
) {
}
