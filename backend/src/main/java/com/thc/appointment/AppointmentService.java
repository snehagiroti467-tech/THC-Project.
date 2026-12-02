package com.thc.appointment;

import com.thc.audit.AuditService;
import com.thc.appointment.dto.AppointmentDto;
import com.thc.appointment.dto.CreateAppointmentRequest;
import com.thc.billing.BillingService;
import com.thc.billing.Payment;
import com.thc.billing.PaymentRepository;
import com.thc.billing.PaymentStatus;
import com.thc.consultation.Consultation;
import com.thc.consultation.ConsultationRepository;
import com.thc.consultation.ConsultationStatus;
import com.thc.doctor.Doctor;
import com.thc.doctor.DoctorAvailabilitySlot;
import com.thc.doctor.DoctorAvailabilitySlotRepository;
import com.thc.doctor.DoctorRepository;
import com.thc.doctor.VerificationStatus;
import com.thc.exception.BadRequestException;
import com.thc.exception.ConflictException;
import com.thc.exception.ForbiddenException;
import com.thc.exception.ResourceNotFoundException;
import com.thc.patient.Patient;
import com.thc.patient.PatientRepository;
import com.thc.security.CustomUserDetails;
import com.thc.security.Role;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final DoctorAvailabilitySlotRepository slotRepository;
    private final PatientRepository patientRepository;
    private final ConsultationRepository consultationRepository;
    private final PaymentRepository paymentRepository;
    private final BillingService billingService;
    private final MongoTemplate mongoTemplate;
    private final AuditService auditService;

    public AppointmentService(
            AppointmentRepository appointmentRepository,
            DoctorRepository doctorRepository,
            DoctorAvailabilitySlotRepository slotRepository,
            PatientRepository patientRepository,
            ConsultationRepository consultationRepository,
            PaymentRepository paymentRepository,
            BillingService billingService,
            MongoTemplate mongoTemplate,
            AuditService auditService) {
        this.appointmentRepository = appointmentRepository;
        this.doctorRepository = doctorRepository;
        this.slotRepository = slotRepository;
        this.patientRepository = patientRepository;
        this.consultationRepository = consultationRepository;
        this.paymentRepository = paymentRepository;
        this.billingService = billingService;
        this.mongoTemplate = mongoTemplate;
        this.auditService = auditService;
    }

    public AppointmentDto bookAppointment(CreateAppointmentRequest req, CustomUserDetails caller) {
        Patient patient = patientRepository.findByUserId(caller.getUserId())
                .orElseThrow(() -> new ForbiddenException("Only registered patients can book appointments"));

        Doctor doctor = doctorRepository.findById(req.doctorId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        if (!doctor.isUserActive() || doctor.getVerificationStatus() == VerificationStatus.SUSPENDED) {
            throw new BadRequestException("Selected doctor is currently unavailable for booking");
        }
        if (doctor.getVerificationStatus() != VerificationStatus.VERIFIED) {
            throw new BadRequestException("Selected doctor is pending verification");
        }

        DoctorAvailabilitySlot claimedSlot = null;
        LocalDateTime start;
        LocalDateTime end;

        if (req.slotId() != null && !req.slotId().isBlank()) {
            // Atomic find-and-modify prevents concurrent double-booking of the same slot
            Query claimQuery = new Query(new Criteria().andOperator(
                    Criteria.where("_id").is(req.slotId()),
                    Criteria.where("doctorId").is(doctor.getId()),
                    Criteria.where("available").is(true)
            ));
            claimedSlot = mongoTemplate.findAndModify(
                    claimQuery,
                    new Update().set("available", false),
                    FindAndModifyOptions.options().returnNew(true),
                    DoctorAvailabilitySlot.class
            );
            if (claimedSlot == null) {
                DoctorAvailabilitySlot existing = slotRepository.findById(req.slotId()).orElse(null);
                if (existing == null) {
                    throw new ResourceNotFoundException("Time slot not found");
                }
                if (!existing.getDoctorId().equals(doctor.getId())) {
                    throw new BadRequestException("Selected time slot does not belong to the chosen doctor");
                }
                throw new ConflictException("Selected time slot has already been booked");
            }
            start = LocalDateTime.of(claimedSlot.getSlotDate(), claimedSlot.getStartTime());
            end = LocalDateTime.of(claimedSlot.getSlotDate(), claimedSlot.getEndTime());
        } else {
            if (req.scheduledStart() == null || req.scheduledEnd() == null) {
                throw new BadRequestException("Either slotId or scheduledStart/scheduledEnd must be provided");
            }
            start = req.scheduledStart();
            end = req.scheduledEnd();
        }

        try {
            if (!start.isAfter(LocalDateTime.now())) {
                throw new BadRequestException("Appointments must be scheduled for a future date and time");
            }
            if (!end.isAfter(start)) {
                throw new BadRequestException("Appointment end time must be after start time");
            }
            if (hasActiveOverlap("doctorId", doctor.getId(), start, end)) {
                throw new ConflictException("Doctor already has a booking overlapping this time window");
            }
            if (hasActiveOverlap("patientId", patient.getId(), start, end)) {
                throw new ConflictException("You already have another appointment scheduled during this time window");
            }
        } catch (RuntimeException ex) {
            if (claimedSlot != null) {
                claimedSlot.setAvailable(true);
                slotRepository.save(claimedSlot);
            }
            throw ex;
        }

        Appointment appointment = new Appointment();
        appointment.setAppointmentCode("APT-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase());
        appointment.setPatientId(patient.getId());
        appointment.setPatientUserId(patient.getUserId());
        appointment.setPatientName(patient.getFullName());
        appointment.setPatientEmail(patient.getEmail());
        appointment.setDoctorId(doctor.getId());
        appointment.setDoctorUserId(doctor.getUserId());
        appointment.setDoctorName(doctor.getFullName());
        appointment.setDoctorSpecialization(doctor.getSpecialization());
        appointment.setConsultationFee(doctor.getConsultationFee());
        appointment.setSlotId(claimedSlot != null ? claimedSlot.getId() : null);
        appointment.setScheduledStart(start);
        appointment.setScheduledEnd(end);
        appointment.setStatus(AppointmentStatus.PENDING_PAYMENT);
        appointment.setReasonForVisit(req.reasonForVisit().trim());

        Appointment saved = appointmentRepository.save(appointment);
        Payment invoice = billingService.createInvoiceForAppointment(saved);

        auditService.record(caller.getUserId(), caller.getUsername(), "APPOINTMENT_BOOKED",
                "APPOINTMENT", saved.getId(),
                saved.getAppointmentCode() + " invoice=" + invoice.getInvoiceNumber());

        return AppointmentDto.from(saved, null, invoice);
    }

    public List<AppointmentDto> getMyAppointments(CustomUserDetails caller) {
        List<Appointment> appointments = switch (caller.getRole()) {
            case PATIENT -> appointmentRepository.findByPatientUserIdOrderByScheduledStartDesc(caller.getUserId());
            case DOCTOR -> appointmentRepository.findByDoctorUserIdOrderByScheduledStartDesc(caller.getUserId());
            case ADMIN -> appointmentRepository.findAllByOrderByScheduledStartDesc();
        };
        return appointments.stream().map(this::toDto).toList();
    }

    public AppointmentDto getByIdAuthorized(String appointmentId, CustomUserDetails caller) {
        Appointment appt = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));
        assertParticipantOrAdmin(appt, caller);
        return toDto(appt);
    }

    public AppointmentDto cancelAppointment(String appointmentId, String reason, CustomUserDetails caller) {
        Appointment appt = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));
        assertParticipantOrAdmin(appt, caller);

        if (appt.getStatus() == AppointmentStatus.COMPLETED || appt.getStatus() == AppointmentStatus.CANCELLED) {
            throw new ConflictException("Cannot cancel an appointment that is already " + appt.getStatus());
        }

        Consultation consultation = consultationRepository.findByAppointmentId(appt.getId()).orElse(null);
        if (consultation != null && consultation.getStatus() == ConsultationStatus.IN_PROGRESS) {
            throw new ConflictException("Cannot cancel a consultation that is currently in progress");
        }

        appt.setStatus(AppointmentStatus.CANCELLED);
        appt.setUpdatedAt(Instant.now());
        appt.setCancellationReason(
                (reason != null && !reason.isBlank()) ? reason.trim() : "Cancelled by " + caller.getRole().name().toLowerCase());

        if (appt.getSlotId() != null && appt.getScheduledStart().isAfter(LocalDateTime.now())) {
            slotRepository.findById(appt.getSlotId()).ifPresent(slot -> {
                slot.setAvailable(true);
                slotRepository.save(slot);
            });
        }

        if (consultation != null) {
            consultation.setStatus(ConsultationStatus.CANCELLED);
            consultationRepository.save(consultation);
        }

        Payment payment = paymentRepository.findByAppointmentId(appt.getId()).orElse(null);
        if (payment != null && payment.getStatus() == PaymentStatus.PAID) {
            payment.setStatus(PaymentStatus.REFUNDED);
            payment.setRefundedAt(Instant.now());
            paymentRepository.save(payment);
        }

        Appointment saved = appointmentRepository.save(appt);
        auditService.record(caller.getUserId(), caller.getUsername(), "APPOINTMENT_CANCELLED",
                "APPOINTMENT", saved.getId(), saved.getCancellationReason());
        return AppointmentDto.from(saved, consultation, payment);
    }

    private boolean hasActiveOverlap(String field, String ownerId, LocalDateTime start, LocalDateTime end) {
        Query q = new Query(new Criteria().andOperator(
                Criteria.where(field).is(ownerId),
                Criteria.where("status").in(List.of(AppointmentStatus.PENDING_PAYMENT, AppointmentStatus.CONFIRMED)),
                Criteria.where("scheduledStart").lt(end),
                Criteria.where("scheduledEnd").gt(start)
        ));
        return mongoTemplate.exists(q, Appointment.class);
    }

    private AppointmentDto toDto(Appointment appt) {
        Consultation consultation = consultationRepository.findByAppointmentId(appt.getId()).orElse(null);
        Payment payment = paymentRepository.findByAppointmentId(appt.getId()).orElse(null);
        return AppointmentDto.from(appt, consultation, payment);
    }

    private void assertParticipantOrAdmin(Appointment appt, CustomUserDetails caller) {
        if (caller.getRole() == Role.ADMIN) {
            return;
        }
        boolean isPatient = appt.getPatientUserId().equals(caller.getUserId());
        boolean isDoctor = appt.getDoctorUserId().equals(caller.getUserId());
        if (!isPatient && !isDoctor) {
            throw new ForbiddenException("Access denied to this appointment record");
        }
    }
}
