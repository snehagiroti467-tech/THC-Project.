package com.thc.consultation;

import com.thc.appointment.Appointment;
import com.thc.appointment.AppointmentRepository;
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

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;

@Service
public class ConsultationService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final ConsultationRepository consultationRepository;
    private final AppointmentRepository appointmentRepository;
    private final AuditService auditService;

    public ConsultationService(
            ConsultationRepository consultationRepository,
            AppointmentRepository appointmentRepository,
            AuditService auditService) {
        this.consultationRepository = consultationRepository;
        this.appointmentRepository = appointmentRepository;
        this.auditService = auditService;
    }

    public Consultation createForConfirmedAppointment(Appointment appointment) {
        return consultationRepository.findByAppointmentId(appointment.getId())
                .orElseGet(() -> {
                    Consultation consultation = new Consultation();
                    consultation.setAppointmentId(appointment.getId());
                    consultation.setAppointmentCode(appointment.getAppointmentCode());
                    consultation.setPatientId(appointment.getPatientId());
                    consultation.setPatientUserId(appointment.getPatientUserId());
                    consultation.setPatientName(appointment.getPatientName());
                    consultation.setDoctorId(appointment.getDoctorId());
                    consultation.setDoctorUserId(appointment.getDoctorUserId());
                    consultation.setDoctorName(appointment.getDoctorName());
                    consultation.setDoctorSpecialization(appointment.getDoctorSpecialization());
                    consultation.setScheduledStart(appointment.getScheduledStart());
                    consultation.setScheduledEnd(appointment.getScheduledEnd());
                    consultation.setReasonForVisit(appointment.getReasonForVisit());
                    consultation.setRoomToken(generateRoomToken());
                    consultation.setStatus(ConsultationStatus.SCHEDULED);
                    return consultationRepository.save(consultation);
                });
    }

    public List<ConsultationDto> getMyConsultations(CustomUserDetails caller) {
        List<Consultation> list = switch (caller.getRole()) {
            case PATIENT -> consultationRepository.findByPatientUserIdOrderByCreatedAtDesc(caller.getUserId());
            case DOCTOR -> consultationRepository.findByDoctorUserIdOrderByCreatedAtDesc(caller.getUserId());
            case ADMIN -> consultationRepository.findAllByOrderByCreatedAtDesc();
        };
        return list.stream().map(ConsultationDto::from).toList();
    }

    public ConsultationDto getByIdAuthorized(String consultationId, CustomUserDetails caller) {
        Consultation consultation = consultationRepository.findById(consultationId)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found"));
        assertParticipantOrAdmin(consultation, caller);
        return ConsultationDto.from(consultation);
    }

    public ConsultationDto getByRoomTokenAuthorized(String roomToken, CustomUserDetails caller) {
        Consultation consultation = consultationRepository.findByRoomToken(roomToken)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation room not found"));
        assertParticipantOrAdmin(consultation, caller);
        Appointment appt = appointmentRepository.findById(consultation.getAppointmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Parent appointment not found"));
        if (appt.getStatus() == AppointmentStatus.PENDING_PAYMENT) {
            throw new ForbiddenException("Consultation payment must be completed before accessing the video room");
        }
        return ConsultationDto.from(consultation);
    }

    public boolean canUserAccessRoom(String roomToken, String userId, Role role) {
        if (role == Role.ADMIN) {
            return true;
        }
        return consultationRepository.findByRoomToken(roomToken)
                .map(c -> isParticipant(c, userId)
                        && appointmentRepository.findById(c.getAppointmentId())
                                .map(a -> a.getStatus() != AppointmentStatus.PENDING_PAYMENT)
                                .orElse(false))
                .orElse(false);
    }

    public boolean canUserAccessConsultation(String consultationId, String userId, Role role) {
        if (role == Role.ADMIN) {
            return true;
        }
        return consultationRepository.findById(consultationId)
                .map(c -> isParticipant(c, userId))
                .orElse(false);
    }

    public ConsultationDto startConsultation(String consultationId, CustomUserDetails caller) {
        Consultation consultation = consultationRepository.findById(consultationId)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found"));
        assertParticipantOrAdmin(consultation, caller);

        Appointment appt = appointmentRepository.findById(consultation.getAppointmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));
        if (appt.getStatus() != AppointmentStatus.CONFIRMED) {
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
                "CONSULTATION", saved.getId(), "Room " + saved.getRoomToken() + " in progress");
        return ConsultationDto.from(saved);
    }

    public ConsultationDto completeConsultation(String consultationId, CompleteConsultationRequest req, CustomUserDetails caller) {
        Consultation consultation = consultationRepository.findById(consultationId)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation not found"));

        if (caller.getRole() != Role.ADMIN && !consultation.getDoctorUserId().equals(caller.getUserId())) {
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
        Consultation saved = consultationRepository.save(consultation);

        appointmentRepository.findById(consultation.getAppointmentId()).ifPresent(appt -> {
            appt.setStatus(AppointmentStatus.COMPLETED);
            appt.setUpdatedAt(Instant.now());
            appointmentRepository.save(appt);
        });

        auditService.record(caller.getUserId(), caller.getUsername(), "CONSULTATION_COMPLETED",
                "CONSULTATION", saved.getId(), "Duration=" + durationSeconds + "s");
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

    private boolean isParticipant(Consultation consultation, String userId) {
        return consultation.getPatientUserId().equals(userId)
                || consultation.getDoctorUserId().equals(userId);
    }

    private String generateRoomToken() {
        byte[] bytes = new byte[16];
        SECURE_RANDOM.nextBytes(bytes);
        return "thc-" + HexFormat.of().formatHex(bytes);
    }
}
