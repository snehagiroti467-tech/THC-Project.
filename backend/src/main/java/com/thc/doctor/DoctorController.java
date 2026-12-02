package com.thc.doctor;

import com.thc.doctor.dto.DoctorDto;
import com.thc.doctor.dto.DoctorProfileUpdateRequest;
import com.thc.doctor.dto.SlotDto;
import com.thc.doctor.dto.SlotRequest;
import com.thc.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/doctors")
@Tag(name = "Doctors & Availability (J23-E02)", description = "Doctor directory, profile management, and slot scheduling")
public class DoctorController {

    private final DoctorService doctorService;

    public DoctorController(DoctorService doctorService) {
        this.doctorService = doctorService;
    }

    @GetMapping
    @Operation(summary = "Browse doctors by specialization, search query, or max fee")
    public ResponseEntity<List<DoctorDto>> listDoctors(
            @RequestParam(required = false) String specialization,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) BigDecimal maxFee,
            @RequestParam(defaultValue = "true") boolean verifiedOnly) {
        return ResponseEntity.ok(doctorService.searchDoctors(specialization, query, maxFee, verifiedOnly));
    }

    @GetMapping("/{doctorId}")
    @Operation(summary = "Get public doctor profile by ID")
    public ResponseEntity<DoctorDto> getDoctor(@PathVariable String doctorId) {
        return ResponseEntity.ok(doctorService.getDoctorById(doctorId));
    }

    @GetMapping("/{doctorId}/slots")
    @Operation(summary = "Get future available slots for a doctor")
    public ResponseEntity<List<SlotDto>> getDoctorSlots(
            @PathVariable String doctorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate) {
        return ResponseEntity.ok(doctorService.getAvailableSlots(doctorId, fromDate));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('DOCTOR')")
    @Operation(summary = "Get authenticated doctor's own profile (FR-2.2)")
    public ResponseEntity<DoctorDto> myProfile() {
        return ResponseEntity.ok(doctorService.getMyProfile(SecurityUtils.currentUser().getUserId()));
    }

    @PutMapping("/me")
    @PreAuthorize("hasRole('DOCTOR')")
    @Operation(summary = "Update authenticated doctor's specialization, license, fee, and bio (FR-2.2)")
    public ResponseEntity<DoctorDto> updateMyProfile(@Valid @RequestBody DoctorProfileUpdateRequest request) {
        return ResponseEntity.ok(doctorService.updateMyProfile(SecurityUtils.currentUser().getUserId(), request));
    }

    @GetMapping("/me/slots")
    @PreAuthorize("hasRole('DOCTOR')")
    @Operation(summary = "List authenticated doctor's configured availability slots")
    public ResponseEntity<List<SlotDto>> mySlots() {
        return ResponseEntity.ok(doctorService.getMySlots(SecurityUtils.currentUser().getUserId()));
    }

    @PostMapping("/me/slots")
    @PreAuthorize("hasRole('DOCTOR')")
    @Operation(summary = "Publish a new future availability time slot (FR-2.2)")
    public ResponseEntity<SlotDto> addSlot(@Valid @RequestBody SlotRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(doctorService.addSlot(SecurityUtils.currentUser().getUserId(), request));
    }

    @DeleteMapping("/me/slots/{slotId}")
    @PreAuthorize("hasRole('DOCTOR')")
    @Operation(summary = "Delete an unbooked availability slot")
    public ResponseEntity<Void> deleteSlot(@PathVariable String slotId) {
        doctorService.deleteSlot(SecurityUtils.currentUser().getUserId(), slotId);
        return ResponseEntity.noContent().build();
    }
}
