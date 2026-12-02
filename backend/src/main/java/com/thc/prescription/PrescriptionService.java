package com.thc.prescription;

import com.thc.appointment.Appointment;
import com.thc.appointment.AppointmentRepository;
import com.thc.audit.AuditService;
import com.thc.common.PdfExportService;
import com.thc.consultation.Consultation;
import com.thc.consultation.ConsultationRepository;
import com.thc.consultation.ConsultationStatus;
import com.thc.doctor.Doctor;
import com.thc.doctor.DoctorRepository;
import com.thc.exception.ConflictException;
import com.thc.exception.ForbiddenException;
import com.thc.exception.ResourceNotFoundException;
import com.thc.prescription.dto.CreatePrescriptionRequest;
import com.thc.prescription.dto.MedicationItemDto;
import com.thc.prescription.dto.PrescriptionDto;
import com.thc.security.CustomUserDetails;
import com.thc.security.Role;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
public class PrescriptionService {

    private final PrescriptionRepository prescriptionRepository;
    private final ConsultationRepository consultationRepository;
    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final PdfExportService pdfExportService;
    private final AuditService auditService;

    public PrescriptionService(
            PrescriptionRepository prescriptionRepository,
            ConsultationRepository consultationRepository,
            AppointmentRepository appointmentRepository,
            DoctorRepository doctorRepository,
            PdfExportService pdfExportService,
            AuditService auditService) {
        this.prescriptionRepository = prescriptionRepository;
        this.consultationRepository = consultationRepository;
        this.appointmentRepository = appointmentRepository;
        this.doctorRepository = doctorRepository;
        this.pdfExportService = pdfExportService;
        this.auditService = auditService;
    }

    public PrescriptionDto createPrescription(CreatePrescriptionRequest req, CustomUserDetails caller) {
        Consultation consultation = consultationRepository.findByAppointmentId(req.appointmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Confirmed consultation not found for this appointment"));

        if (!consultation.getDoctorUserId().equals(caller.getUserId())) {
            throw new ForbiddenException("Only the assigned doctor can issue prescriptions for this consultation");
        }
        if (consultation.getStatus() == ConsultationStatus.CANCELLED) {
            throw new ConflictException("Cannot issue prescription for a cancelled consultation");
        }

        Appointment appt = appointmentRepository.findById(consultation.getAppointmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Appointment not found"));
        Doctor doctor = doctorRepository.findById(consultation.getDoctorId())
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));

        Prescription rx = new Prescription();
        rx.setPrescriptionNumber("RX-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase());
        rx.setConsultationId(consultation.getId());
        rx.setAppointmentId(appt.getId());
        rx.setAppointmentCode(appt.getAppointmentCode());
        rx.setDoctorId(doctor.getId());
        rx.setDoctorUserId(doctor.getUserId());
        rx.setDoctorName(doctor.getFullName());
        rx.setDoctorSpecialization(doctor.getSpecialization());
        rx.setMedicalLicenseId(doctor.getMedicalLicenseId());
        rx.setPatientId(appt.getPatientId());
        rx.setPatientUserId(appt.getPatientUserId());
        rx.setPatientName(appt.getPatientName());
        rx.setPatientEmail(appt.getPatientEmail());
        rx.setDiagnosisNotes(req.diagnosisNotes().trim());
        rx.setAdvice(req.advice() != null ? req.advice().trim() : null);
        rx.setValidUntil(req.validUntil() != null ? req.validUntil() : LocalDate.now().plusDays(30));

        for (MedicationItemDto item : req.medications()) {
            PrescriptionMedication med = new PrescriptionMedication();
            med.setDrugName(item.drugName().trim());
            med.setDosage(item.dosage().trim());
            med.setFrequency(item.frequency().trim());
            med.setDuration(item.duration().trim());
            med.setInstructions(item.instructions() != null ? item.instructions().trim() : null);
            rx.addMedication(med);
        }

        Prescription saved = prescriptionRepository.save(rx);
        auditService.record(caller.getUserId(), caller.getUsername(), "PRESCRIPTION_ISSUED",
                "PRESCRIPTION", saved.getId(), saved.getPrescriptionNumber());
        return PrescriptionDto.from(saved);
    }

    public List<PrescriptionDto> getMyPrescriptions(CustomUserDetails caller) {
        List<Prescription> list = switch (caller.getRole()) {
            case PATIENT -> prescriptionRepository.findByPatientUserIdOrderByIssuedAtDesc(caller.getUserId());
            case DOCTOR -> prescriptionRepository.findByDoctorUserIdOrderByIssuedAtDesc(caller.getUserId());
            case ADMIN -> prescriptionRepository.findAllByOrderByIssuedAtDesc();
        };
        return list.stream().map(PrescriptionDto::from).toList();
    }

    public PrescriptionDto getByIdAuthorized(String prescriptionId, CustomUserDetails caller) {
        Prescription rx = findAndVerifyAccess(prescriptionId, caller);
        return PrescriptionDto.from(rx);
    }

    public byte[] exportPdf(String prescriptionId, CustomUserDetails caller) {
        Prescription rx = findAndVerifyAccess(prescriptionId, caller);
        return pdfExportService.generatePrescriptionPdf(rx);
    }

    private Prescription findAndVerifyAccess(String prescriptionId, CustomUserDetails caller) {
        Prescription rx = prescriptionRepository.findById(prescriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Prescription not found"));
        if (caller.getRole() == Role.ADMIN) {
            return rx;
        }
        boolean isPatient = rx.getPatientUserId().equals(caller.getUserId());
        boolean isDoctor = rx.getDoctorUserId().equals(caller.getUserId());
        if (!isPatient && !isDoctor) {
            throw new ForbiddenException("Access denied to this prescription record");
        }
        return rx;
    }
}
