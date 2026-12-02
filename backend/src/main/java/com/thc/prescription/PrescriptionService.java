package com.thc.prescription;

import com.thc.audit.AuditService;
import com.thc.common.PdfExportService;
import com.thc.consultation.Consultation;
import com.thc.consultation.ConsultationRepository;
import com.thc.consultation.ConsultationStatus;
import com.thc.exception.ConflictException;
import com.thc.exception.ForbiddenException;
import com.thc.exception.ResourceNotFoundException;
import com.thc.prescription.dto.CreatePrescriptionRequest;
import com.thc.prescription.dto.MedicationItemDto;
import com.thc.prescription.dto.PrescriptionDto;
import com.thc.security.CustomUserDetails;
import com.thc.security.Role;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
public class PrescriptionService {

    private final PrescriptionRepository prescriptionRepository;
    private final ConsultationRepository consultationRepository;
    private final PdfExportService pdfExportService;
    private final AuditService auditService;

    public PrescriptionService(
            PrescriptionRepository prescriptionRepository,
            ConsultationRepository consultationRepository,
            PdfExportService pdfExportService,
            AuditService auditService) {
        this.prescriptionRepository = prescriptionRepository;
        this.consultationRepository = consultationRepository;
        this.pdfExportService = pdfExportService;
        this.auditService = auditService;
    }

    @Transactional
    public PrescriptionDto createPrescription(CreatePrescriptionRequest req, CustomUserDetails caller) {
        Consultation consultation = consultationRepository.findByAppointmentId(req.appointmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Confirmed consultation not found for this appointment"));

        if (!consultation.getAppointment().getDoctor().getUser().getId().equals(caller.getUserId())) {
            throw new ForbiddenException("Only the assigned doctor can issue prescriptions for this consultation");
        }
        if (consultation.getStatus() == ConsultationStatus.CANCELLED) {
            throw new ConflictException("Cannot issue prescription for a cancelled consultation");
        }

        Prescription rx = new Prescription();
        rx.setPrescriptionNumber("RX-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase());
        rx.setConsultation(consultation);
        rx.setAppointment(consultation.getAppointment());
        rx.setDoctor(consultation.getAppointment().getDoctor());
        rx.setPatient(consultation.getAppointment().getPatient());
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
                "PRESCRIPTION", String.valueOf(saved.getId()), saved.getPrescriptionNumber());
        return PrescriptionDto.from(saved);
    }

    @Transactional(readOnly = true)
    public List<PrescriptionDto> getMyPrescriptions(CustomUserDetails caller) {
        List<Prescription> list = switch (caller.getRole()) {
            case PATIENT -> prescriptionRepository.findByPatientUserIdOrderByIssuedAtDesc(caller.getUserId());
            case DOCTOR -> prescriptionRepository.findByDoctorUserIdOrderByIssuedAtDesc(caller.getUserId());
            case ADMIN -> prescriptionRepository.findAllByOrderByIssuedAtDesc();
        };
        return list.stream().map(PrescriptionDto::from).toList();
    }

    @Transactional(readOnly = true)
    public PrescriptionDto getByIdAuthorized(Long prescriptionId, CustomUserDetails caller) {
        Prescription rx = findAndVerifyAccess(prescriptionId, caller);
        return PrescriptionDto.from(rx);
    }

    @Transactional(readOnly = true)
    public byte[] exportPdf(Long prescriptionId, CustomUserDetails caller) {
        Prescription rx = findAndVerifyAccess(prescriptionId, caller);
        return pdfExportService.generatePrescriptionPdf(rx);
    }

    private Prescription findAndVerifyAccess(Long prescriptionId, CustomUserDetails caller) {
        Prescription rx = prescriptionRepository.findById(prescriptionId)
                .orElseThrow(() -> new ResourceNotFoundException("Prescription not found"));
        if (caller.getRole() == Role.ADMIN) {
            return rx;
        }
        boolean isPatient = rx.getPatient().getUser().getId().equals(caller.getUserId());
        boolean isDoctor = rx.getDoctor().getUser().getId().equals(caller.getUserId());
        if (!isPatient && !isDoctor) {
            throw new ForbiddenException("Access denied to this prescription record");
        }
        return rx;
    }
}
