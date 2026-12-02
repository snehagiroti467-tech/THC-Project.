package com.thc.patient;

import com.thc.patient.dto.PatientDto;
import com.thc.patient.dto.PatientProfileUpdateRequest;
import com.thc.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/patients")
@Tag(name = "Patient Profiles (J23-E02)", description = "Patient health demographics, allergies, history, and emergency contact")
public class PatientController {

    private final PatientService patientService;

    public PatientController(PatientService patientService) {
        this.patientService = patientService;
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('PATIENT')")
    @Operation(summary = "Get authenticated patient's health profile (FR-2.3)")
    public ResponseEntity<PatientDto> myProfile() {
        return ResponseEntity.ok(patientService.getMyProfile(SecurityUtils.currentUser().getUserId()));
    }

    @PutMapping("/me")
    @PreAuthorize("hasRole('PATIENT')")
    @Operation(summary = "Update authenticated patient's health profile (FR-2.3)")
    public ResponseEntity<PatientDto> updateMyProfile(@Valid @RequestBody PatientProfileUpdateRequest request) {
        return ResponseEntity.ok(patientService.updateMyProfile(SecurityUtils.currentUser().getUserId(), request));
    }

    @GetMapping("/{patientId}")
    @Operation(summary = "View patient health profile (strict RBAC: self, assigned doctor, or admin)")
    public ResponseEntity<PatientDto> getById(@PathVariable String patientId) {
        return ResponseEntity.ok(
                patientService.getPatientProfileForAuthorizedUser(patientId, SecurityUtils.currentUser()));
    }
}
