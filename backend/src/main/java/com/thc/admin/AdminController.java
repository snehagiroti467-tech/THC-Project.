package com.thc.admin;

import com.thc.admin.dto.AdminOverviewDto;
import com.thc.admin.dto.AuditLogDto;
import com.thc.admin.dto.VerifyDoctorRequest;
import com.thc.auth.dto.UserSummaryDto;
import com.thc.billing.BillingService;
import com.thc.billing.dto.FeePolicyDto;
import com.thc.billing.dto.PaymentDto;
import com.thc.billing.dto.UpdateFeePolicyRequest;
import com.thc.doctor.dto.DoctorDto;
import com.thc.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin Console (J23-E02 & E05)", description = "Doctor verification, user governance, fee policy config, billing ledger & audit export")
public class AdminController {

    private final AdminService adminService;
    private final BillingService billingService;

    public AdminController(AdminService adminService, BillingService billingService) {
        this.adminService = adminService;
        this.billingService = billingService;
    }

    @GetMapping("/overview")
    @Operation(summary = "Fetch admin platform metrics and recent audit logs")
    public ResponseEntity<AdminOverviewDto> overview() {
        return ResponseEntity.ok(adminService.getOverview());
    }

    @GetMapping("/users")
    @Operation(summary = "List all registered platform users")
    public ResponseEntity<List<UserSummaryDto>> listUsers() {
        return ResponseEntity.ok(adminService.listUsers());
    }

    @PatchMapping("/users/{userId}/active")
    @Operation(summary = "Activate or deactivate a platform user account")
    public ResponseEntity<UserSummaryDto> setUserActive(@PathVariable String userId, @RequestParam boolean active) {
        return ResponseEntity.ok(adminService.setUserActive(userId, active, SecurityUtils.currentUser()));
    }

    @GetMapping("/doctors")
    @Operation(summary = "List all doctors including pending and suspended profiles")
    public ResponseEntity<List<DoctorDto>> listDoctors() {
        return ResponseEntity.ok(adminService.listAllDoctors());
    }

    @PatchMapping("/doctors/{doctorId}/verification")
    @Operation(summary = "Verify or suspend a doctor onboarding profile")
    public ResponseEntity<DoctorDto> verifyDoctor(
            @PathVariable String doctorId,
            @Valid @RequestBody VerifyDoctorRequest request) {
        return ResponseEntity.ok(adminService.updateDoctorVerification(doctorId, request.status(), SecurityUtils.currentUser()));
    }

    @GetMapping("/fee-policy")
    @Operation(summary = "Get active consultation fee and tax policy")
    public ResponseEntity<FeePolicyDto> getFeePolicy() {
        return ResponseEntity.ok(billingService.getActivePolicyDto());
    }

    @PutMapping("/fee-policy")
    @Operation(summary = "Update active consultation fee limits, tax %, and service charge")
    public ResponseEntity<FeePolicyDto> updateFeePolicy(@Valid @RequestBody UpdateFeePolicyRequest request) {
        return ResponseEntity.ok(adminService.updateFeePolicy(request, SecurityUtils.currentUser()));
    }

    @GetMapping("/payments")
    @Operation(summary = "View platform-wide billing and transaction ledger")
    public ResponseEntity<List<PaymentDto>> allPayments() {
        return ResponseEntity.ok(adminService.listAllPayments());
    }

    @GetMapping("/audit-logs")
    @Operation(summary = "List recent system audit logs")
    public ResponseEntity<List<AuditLogDto>> auditLogs() {
        return ResponseEntity.ok(adminService.listAuditLogs());
    }

    @GetMapping("/audit-logs/export")
    @Operation(summary = "Export system audit report as CSV")
    public ResponseEntity<byte[]> exportAuditCsv() {
        byte[] csv = adminService.exportAuditLogsCsv().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"thc-audit-report.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(csv);
    }
}
