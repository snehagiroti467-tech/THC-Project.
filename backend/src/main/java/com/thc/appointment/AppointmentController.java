package com.thc.appointment;

import com.thc.appointment.dto.AppointmentDto;
import com.thc.appointment.dto.CancelAppointmentRequest;
import com.thc.appointment.dto.CreateAppointmentRequest;
import com.thc.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/appointments")
@Tag(name = "Appointments (J23-E03)", description = "Double-booking-safe consultation booking and lifecycle")
public class AppointmentController {

    private final AppointmentService appointmentService;

    public AppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @PostMapping
    @PreAuthorize("hasRole('PATIENT')")
    @Operation(summary = "Book a virtual consultation slot and generate invoice (FR-3.1, FR-5.1)")
    public ResponseEntity<AppointmentDto> book(@Valid @RequestBody CreateAppointmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(appointmentService.bookAppointment(request, SecurityUtils.currentUser()));
    }

    @GetMapping
    @Operation(summary = "List appointments for the current user (or all for Admin)")
    public ResponseEntity<List<AppointmentDto>> listMine() {
        return ResponseEntity.ok(appointmentService.getMyAppointments(SecurityUtils.currentUser()));
    }

    @GetMapping("/{appointmentId}")
    @Operation(summary = "Get appointment details by ID")
    public ResponseEntity<AppointmentDto> getById(@PathVariable String appointmentId) {
        return ResponseEntity.ok(appointmentService.getByIdAuthorized(appointmentId, SecurityUtils.currentUser()));
    }

    @PostMapping("/{appointmentId}/cancel")
    @Operation(summary = "Cancel an appointment, release future slot, and refund if paid (FR-3.3)")
    public ResponseEntity<AppointmentDto> cancel(
            @PathVariable String appointmentId,
            @RequestBody(required = false) CancelAppointmentRequest request) {
        String reason = request != null ? request.reason() : null;
        return ResponseEntity.ok(appointmentService.cancelAppointment(appointmentId, reason, SecurityUtils.currentUser()));
    }
}
