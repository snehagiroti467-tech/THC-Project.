package com.thc.consultation;

import com.thc.appointment.Appointment;
import com.thc.appointment.AppointmentStatus;
import com.thc.audit.AuditService;
import com.thc.consultation.dto.CompleteConsultationRequest;
import com.thc.consultation.dto.ConsultationDto;
import com.thc.exception.BadRequestException;
import com.thc.exception.ConflictException;
import com.thc.exception.ForbiddenException;
import com.thc.exception.ResourceNotFoundException;
import com.thc.security.CustomUserDetails;
import com.thc.security.Role;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;

@Service
public class ConsultationService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final ConsultationRepository consultationRepository;
    private final AuditService auditService;

    public ConsultationService(ConsultationRepository consultationRepository, AuditService auditService) {
        this.consultationRepository = consultationRepository;
        this.auditService = auditService;
    }

    @Transactional
    public Consultation createForConfirmedAppointment(Appointment appointment) {
        return consultationRepository.findByAppointmentId(appointment.getId())
                .orElseGet(() -> {
                    Consultation consultation = new Consultation();
                    consultation.setAppointment(appointment);
                    consultation.setRoomToken(generateRoomToken());
                    consultation.setStatus(ConsultationStatus.SCHEDULED);
                    return consultationRepository.save(consultation);
                });
    }

    @Transactional(readOnly = true)
    public List<ConsultationDto> getMyConsultations(CustomUserDetails caller) {
        List<Consultation> list = switch (caller.getRole()) {
            case PATIENT -> consultationRepository.findByAppointmentPatientUserIdOrderByCreatedAtDesc(caller.getUserId());
            case DOCTOR -> consultationRepository.findByAppointmentDoctorUserIdOrderByCreatedAtDesc(caller.getUserId());
            case ADMIN -> consultationRepository.findAll();
        };
        return list.stream().map(ConsultationDto::from).toList();
    }

    @Transactional(readOnly = true)
    public ConsultationDto getByIdAuthorized(Long consultationId, CustomUserDetails caller) {
        Consultation consultation = consultationRepository.findById(consultationId)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found"));
        assertParticipantOrAdmin(consultation, caller);
        return ConsultationDto.from(consultation);
    }

    @Transactional(readOnly = true)
    public ConsultationDto getByRoomTokenAuthorized(String roomToken, CustomUserDetails caller) {
        Consultation consultation = consultationRepository.findByRoomToken(roomToken)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation room not found"));
        assertParticipantOrAdmin(consultation, caller);
        if (consultation.getAppointment().getStatus() == AppointmentStatus.PENDING_PAYMENT) {
            throw new ForbiddenException("Consultation payment must be completed before accessing the video room");
        }
        return ConsultationDto.from(consultation);
    }

    @Transactional(readOnly = true)
    public boolean canUserAccessRoom(String roomToken, Long userId, Role role) {
        if (role == Role.ADMIN) {
            return true;
        }
        return consultationRepository.findByRoomToken(roomToken)
                .map(c -> isParticipant(c, userId)
                        && c.getAppointment().getStatus() != AppointmentStatus.PENDING_PAYMENT)
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public boolean canUserAccessConsultation(Long consultationId, Long userId, Role role) {
        if (role == Role.ADMIN) {
            return true;
        }
        return consultationRepository.findById(consultationId)
                .map(c -> isParticipant(c, userId))
                .orElse(false);
    }

    @Transactional
    public ConsultationDto startConsultation(Long consultationId, CustomUserDetails caller) {
        Consultation consultation = consultationRepository.findById(consultationId)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found"));
        assertParticipantOrAdmin(consultation, caller);

        if (consultation.getAppointment().getStatus() != AppointmentStatus.CONFIRMED) {
            throw new ConflictException("Appointment must be CONFIRMED and paid before starting consultation");
        }
        if (consultation.getStatus() == ConsultationStatus.IN_PROGRESS) {
            return ConsultationDto.from(consultation);
        }
        if (consultation.getStatus() != ConsultationStatus.SCHEDULED) {
            throw new ConflictException("Cannot start consultation from state: " + consultation.getStatus());
        }

        consultation.setStatus(ConsultationStatus.IN_PROGRESS);
        consultation.setStartedAt(Instant.now());
        Consultation saved = consultationRepository.save(consultation);

        auditService.record(caller.getUserId(), caller.getUsername(), "CONSULTATION_STARTED",
                "CONSULTATION", String.valueOf(saved.getId()), "Room " + saved.getRoomToken() + " in progress");
        return ConsultationDto.from(saved);
    }

    @Transactional
    public ConsultationDto completeConsultation(Long consultationId, CompleteConsultationRequest req, CustomUserDetails caller) {
        Consultation consultation = consultationRepository.findById(consultationId)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found"));

        if (caller.getRole() != Role.ADMIN
                && !consultation.getAppointment().getDoctor().getUser().getId().equals(caller.getUserId())) {
            throw new ForbiddenException("Only the assigned doctor or administrator can complete the consultation");
        }
        if (consultation.getStatus() != ConsultationStatus.IN_PROGRESS) {
            throw new BadRequestException("Consultation must be IN_PROGRESS before completing (current: "
                    + consultation.getStatus() + ")");
        }

        Instant endedAt = Instant.now();
        Instant startedAt = consultation.getStartedAt() != null ? consultation.getStartedAt() : endedAt;
        long durationSeconds = Math.max(1L, Duration.between(startedAt, endedAt).getSeconds());

        consultation.setStatus(ConsultationStatus.COMPLETED);
        consultation.setEndedAt(endedAt);
        consultation.setDurationSeconds(durationSeconds);
        if (req != null && req.clinicalNotes() != null) {
            consultation.setClinicalNotes(req.clinicalNotes().trim());
        }
        consultation.getAppointment().setStatus(AppointmentStatus.COMPLETED);

        Consultation saved = consultationRepository.save(consultation);
        auditService.record(caller.getUserId(), caller.getUsername(), "CONSULTATION_COMPLETED",
                "CONSULTATION", String.valueOf(saved.getId()), "Duration=" + durationSeconds + "s");
        return ConsultationDto.from(saved);
    }

    public void assertParticipantOrAdmin(Consultation consultation, CustomUserDetails caller) {
        if (caller.getRole() == Role.ADMIN) {
            return;
        }
        if (!isParticipant(consultation, caller.getUserId())) {
            throw new ForbiddenException("You are not a participant of this consultation");
        }
    }

    private boolean isParticipant(Consultation consultation, Long userId) {
        var appt = consultation.getAppointment();
        return appt.getPatient().getUser().getId().equals(userId)
                || appt.getDoctor().getUser().getId().equals(userId);
    }

    private String generateRoomToken() {
        byte[] bytes = new byte[16];
        SECURE_RANDOM.nextBytes(bytes);
        return "thc-" + HexFormat.of().formatHex(bytes);
    }
}
