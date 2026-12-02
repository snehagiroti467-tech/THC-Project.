package com.thc.admin.dto;

import java.math.BigDecimal;
import java.util.List;

public record AdminOverviewDto(
        long totalUsers,
        long totalDoctors,
        long verifiedDoctors,
        long pendingDoctors,
        long totalPatients,
        long totalAppointments,
        BigDecimal totalPaidRevenue,
        List<AuditLogDto> recentAuditLogs
) {
}
