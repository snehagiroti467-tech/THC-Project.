package com.thc.consultation;

import com.thc.consultation.dto.CompleteConsultationRequest;
import com.thc.consultation.dto.ConsultationDto;
import com.thc.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/consultations")
@Tag(name = "Video Consultations (J23-E03)", description = "Encrypted session room tokens and lifecycle state machine")
public class ConsultationController {

    private final ConsultationService consultationService;

    public ConsultationController(ConsultationService consultationService) {
        this.consultationService = consultationService;
    }

    @GetMapping
    @Operation(summary = "List consultations for the authenticated user")
    public ResponseEntity<List<ConsultationDto>> myConsultations() {
        return ResponseEntity.ok(consultationService.getMyConsultations(SecurityUtils.currentUser()));
    }

    @GetMapping("/{consultationId}")
    @Operation(summary = "Get consultation details by ID")
    public ResponseEntity<ConsultationDto> getById(@PathVariable String consultationId) {
        return ResponseEntity.ok(consultationService.getByIdAuthorized(consultationId, SecurityUtils.currentUser()));
    }

    @GetMapping("/room/{roomToken}")
    @Operation(summary = "Resolve and authorize WebRTC room access by room token (FR-3.2)")
    public ResponseEntity<ConsultationDto> getByRoomToken(@PathVariable String roomToken) {
        return ResponseEntity.ok(consultationService.getByRoomTokenAuthorized(roomToken, SecurityUtils.currentUser()));
    }

    @PostMapping("/{consultationId}/start")
    @Operation(summary = "Start consultation session: SCHEDULED -> IN_PROGRESS (FR-3.3)")
    public ResponseEntity<ConsultationDto> start(@PathVariable String consultationId) {
        return ResponseEntity.ok(consultationService.startConsultation(consultationId, SecurityUtils.currentUser()));
    }

    @PostMapping("/{consultationId}/complete")
    @Operation(summary = "Complete consultation session and log duration: IN_PROGRESS -> COMPLETED (FR-3.3)")
    public ResponseEntity<ConsultationDto> complete(
            @PathVariable String consultationId,
            @Valid @RequestBody(required = false) CompleteConsultationRequest request) {
        return ResponseEntity.ok(consultationService.completeConsultation(consultationId, request, SecurityUtils.currentUser()));
    }
}
