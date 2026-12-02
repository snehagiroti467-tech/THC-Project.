package com.thc.appointment;

import com.thc.appointment.dto.AppointmentDto;
import com.thc.appointment.dto.CreateAppointmentRequest;
import com.thc.audit.AuditService;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private final AuditService auditService;

    public AppointmentService(
            AppointmentRepository appointmentRepository,
            DoctorRepository doctorRepository,
            DoctorAvailabilitySlotRepository slotRepository,
            PatientRepository patientRepository,
            ConsultationRepository consultationRepository,
            PaymentRepository paymentRepository,
            BillingService billingService,
            AuditService auditService) {
        this.appointmentRepository = appointmentRepository;
        this.doctorRepository = doctorRepository;
        this.slotRepository = slotRepository;
        this.patientRepository = patientRepository;
        this.consultationRepository = consultationRepository;
        this.paymentRepository = paymentRepository;
        this.billingService = billingService;
        this.auditService = auditService;
    }

    @Transactional
    public AppointmentDto bookAppointment(CreateAppointmentRequest req, CustomUserDetails caller) {
        Patient patient = patientRepository.findByUserId(caller.getUserId())
                .orElseThrow(() -> new ForbiddenException("Only registered patients can book appointments"));

        Doctor doctor = doctorRepository.findById(req.doctorId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        if (!doctor.getUser().isActive() || doctor.getVerificationStatus() == VerificationStatus.SUSPENDED) {
            throw new BadRequestException("Selected doctor is currently unavailable for booking");
        }
        if (doctor.getVerificationStatus() != VerificationStatus.VERIFIED) {
            throw new BadRequestException("Selected doctor is pending verification");
        }

        DoctorAvailabilitySlot lockedSlot = null;
        LocalDateTime start;
        LocalDateTime end;

        if (req.slotId() != null) {
            lockedSlot = slotRepository.findByIdForUpdate(req.slotId())
                    .orElseThrow(() -> new ResourceNotFoundException("Time slot not found"));
            if (!lockedSlot.getDoctor().getId().equals(doctor.getId())) {
                throw new BadRequestException("Selected time slot does not belong to the chosen doctor");
            }
            if (!lockedSlot.isAvailable()) {
                throw new ConflictException("Selected time slot has already been booked");
            }
            start = LocalDateTime.of(lockedSlot.getSlotDate(), lockedSlot.getStartTime());
            end = LocalDateTime.of(lockedSlot.getSlotDate(), lockedSlot.getEndTime());
        } else {
            if (req.scheduledStart() == null || req.scheduledEnd() == null) {
                throw new BadRequestException("Either slotId or scheduledStart/scheduledEnd must be provided");
            }
            start = req.scheduledStart();
            end = req.scheduledEnd();
        }

        if (!start.isAfter(LocalDateTime.now())) {
            throw new BadRequestException("Appointments must be scheduled for a future date and time");
        }
        if (!end.isAfter(start)) {
            throw new BadRequestException("Appointment end time must be after start time");
        }
        if (appointmentRepository.existsActiveDoctorConflict(doctor.getId(), start, end)) {
            throw new ConflictException("Doctor already has a booking overlapping this time window");
        }
        if (appointmentRepository.existsActivePatientConflict(patient.getId(), start, end)) {
            throw new ConflictException("You already have another appointment scheduled during this time window");
        }

        if (lockedSlot != null) {
            lockedSlot.setAvailable(false);
            slotRepository.save(lockedSlot);
        }

        Appointment appointment = new Appointment();
        appointment.setAppointmentCode("APT-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase());
        appointment.setPatient(patient);
        appointment.setDoctor(doctor);
        appointment.setSlot(lockedSlot);
        appointment.setScheduledStart(start);
        appointment.setScheduledEnd(end);
        appointment.setStatus(AppointmentStatus.PENDING_PAYMENT);
        appointment.setReasonForVisit(req.reasonForVisit().trim());

        Appointment saved = appointmentRepository.save(appointment);
        Payment invoice = billingService.createInvoiceForAppointment(saved);

        auditService.record(caller.getUserId(), caller.getUsername(), "APPOINTMENT_BOOKED",
                "APPOINTMENT", String.valueOf(saved.getId()),
                saved.getAppointmentCode() + " invoice=" + invoice.getInvoiceNumber());

        return AppointmentDto.from(saved, null, invoice);
    }

    @Transactional(readOnly = true)
    public List<AppointmentDto> getMyAppointments(CustomUserDetails caller) {
        List<Appointment> appointments = switch (caller.getRole()) {
            case PATIENT -> appointmentRepository.findByPatientUserIdOrderByScheduledStartDesc(caller.getUserId());
            case DOCTOR -> appointmentRepository.findByDoctorUserIdOrderByScheduledStartDesc(caller.getUserId());
            case ADMIN -> appointmentRepository.findAllByOrderByScheduledStartDesc();
        };
        return appointments.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public AppointmentDto getByIdAuthorized(Long appointmentId, CustomUserDetails caller) {
        Appointment appt = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));
        assertParticipantOrAdmin(appt, caller);
        return toDto(appt);
    }

    @Transactional
    public AppointmentDto cancelAppointment(Long appointmentId, String reason, CustomUserDetails caller) {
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
        appt.setCancellationReason(
                (reason != null && !reason.isBlank()) ? reason.trim() : "Cancelled by " + caller.getRole().name().toLowerCase());

        if (appt.getSlot() != null && appt.getScheduledStart().isAfter(LocalDateTime.now())) {
            appt.getSlot().setAvailable(true);
            slotRepository.save(appt.getSlot());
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
                "APPOINTMENT", String.valueOf(saved.getId()), saved.getCancellationReason());
        return AppointmentDto.from(saved, consultation, payment);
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
        boolean isPatient = appt.getPatient().getUser().getId().equals(caller.getUserId());
        boolean isDoctor = appt.getDoctor().getUser().getId().equals(caller.getUserId());
        if (!isPatient && !isDoctor) {
            throw new ForbiddenException("Access denied to this appointment record");
        }
    }
}
