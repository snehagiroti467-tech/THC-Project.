package com.thc.prescription;

import com.thc.prescription.dto.CreatePrescriptionRequest;
import com.thc.prescription.dto.PrescriptionDto;
import com.thc.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/prescriptions")
@Tag(name = "Digital Prescriptions (J23-E04)", description = "Create, inspect, and export digital prescriptions as PDF")
public class PrescriptionController {

    private final PrescriptionService prescriptionService;

    public PrescriptionController(PrescriptionService prescriptionService) {
        this.prescriptionService = prescriptionService;
    }

    @PostMapping
    @PreAuthorize("hasRole('DOCTOR')")
    @Operation(summary = "Issue a digital prescription for an appointment (FR-4.1)")
    public ResponseEntity<PrescriptionDto> create(@Valid @RequestBody CreatePrescriptionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(prescriptionService.createPrescription(request, SecurityUtils.currentUser()));
    }

    @GetMapping
    @Operation(summary = "List digital prescriptions accessible to the current user (FR-4.2)")
    public ResponseEntity<List<PrescriptionDto>> listMine() {
        return ResponseEntity.ok(prescriptionService.getMyPrescriptions(SecurityUtils.currentUser()));
    }

    @GetMapping("/{prescriptionId}")
    @Operation(summary = "Get structured prescription details (FR-4.2)")
    public ResponseEntity<PrescriptionDto> getById(@PathVariable String prescriptionId) {
        return ResponseEntity.ok(prescriptionService.getByIdAuthorized(prescriptionId, SecurityUtils.currentUser()));
    }

    @GetMapping("/{prescriptionId}/pdf")
    @Operation(summary = "Download digital prescription summary as PDF (FR-4.2)")
    public ResponseEntity<byte[]> downloadPdf(@PathVariable String prescriptionId) {
        PrescriptionDto dto = prescriptionService.getByIdAuthorized(prescriptionId, SecurityUtils.currentUser());
        byte[] pdf = prescriptionService.exportPdf(prescriptionId, SecurityUtils.currentUser());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + dto.prescriptionNumber() + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
