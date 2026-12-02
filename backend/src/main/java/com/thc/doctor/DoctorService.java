package com.thc.doctor;

import com.thc.admin.FeePolicy;
import com.thc.admin.FeePolicyRepository;
import com.thc.audit.AuditService;
import com.thc.doctor.dto.DoctorDto;
import com.thc.doctor.dto.DoctorProfileUpdateRequest;
import com.thc.doctor.dto.SlotDto;
import com.thc.doctor.dto.SlotRequest;
import com.thc.exception.BadRequestException;
import com.thc.exception.ConflictException;
import com.thc.exception.ForbiddenException;
import com.thc.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final DoctorAvailabilitySlotRepository slotRepository;
    private final FeePolicyRepository feePolicyRepository;
    private final AuditService auditService;

    public DoctorService(
            DoctorRepository doctorRepository,
            DoctorAvailabilitySlotRepository slotRepository,
            FeePolicyRepository feePolicyRepository,
            AuditService auditService) {
        this.doctorRepository = doctorRepository;
        this.slotRepository = slotRepository;
        this.feePolicyRepository = feePolicyRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<DoctorDto> searchDoctors(String specialization, String query, BigDecimal maxFee, boolean verifiedOnly) {
        String specFilter = (specialization == null || specialization.isBlank()) ? null : specialization.trim();
        String queryFilter = (query == null || query.isBlank()) ? null : query.trim();
        return doctorRepository.searchDoctors(specFilter, queryFilter, maxFee, verifiedOnly)
                .stream()
                .map(DoctorDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public DoctorDto getDoctorById(Long doctorId) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        return DoctorDto.from(doctor);
    }

    @Transactional(readOnly = true)
    public DoctorDto getMyProfile(Long userId) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
        return DoctorDto.from(doctor);
    }

    @Transactional
    public DoctorDto updateMyProfile(Long userId, DoctorProfileUpdateRequest req) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));

        String licenseId = req.medicalLicenseId().trim();
        if (!licenseId.equalsIgnoreCase(doctor.getMedicalLicenseId())
                && doctorRepository.existsByMedicalLicenseIdIgnoreCase(licenseId)) {
            throw new ConflictException("Medical license ID is already assigned to another doctor");
        }

        FeePolicy policy = feePolicyRepository.findFirstByActiveTrueOrderByIdDesc().orElse(null);
        if (policy != null) {
            if (req.consultationFee().compareTo(policy.getMinConsultationFee()) < 0
                    || req.consultationFee().compareTo(policy.getMaxConsultationFee()) > 0) {
                throw new BadRequestException(String.format(
                        "Consultation fee must be between %s and %s per active fee policy",
                        policy.getMinConsultationFee(), policy.getMaxConsultationFee()));
            }
        }

        doctor.getUser().setFullName(req.fullName().trim());
        doctor.getUser().setPhone(req.phone() == null ? null : req.phone().trim());
        doctor.setSpecialization(req.specialization().trim());
        doctor.setMedicalLicenseId(licenseId);
        doctor.setConsultationFee(req.consultationFee());
        doctor.setYearsExperience(req.yearsExperience());
        doctor.setQualifications(req.qualifications());
        doctor.setBio(req.bio());

        Doctor saved = doctorRepository.save(doctor);
        auditService.record(userId, saved.getUser().getEmail(), "DOCTOR_PROFILE_UPDATED", "DOCTOR",
                String.valueOf(saved.getId()), "Updated specialization=" + saved.getSpecialization());
        return DoctorDto.from(saved);
    }

    @Transactional(readOnly = true)
    public List<SlotDto> getAvailableSlots(Long doctorId, LocalDate fromDate) {
        if (!doctorRepository.existsById(doctorId)) {
            throw new ResourceNotFoundException("Doctor not found");
        }
        LocalDate effectiveDate = fromDate != null ? fromDate : LocalDate.now();
        return slotRepository
                .findByDoctorIdAndAvailableTrueAndSlotDateGreaterThanEqualOrderBySlotDateAscStartTimeAsc(
                        doctorId, effectiveDate)
                .stream()
                .filter(slot -> LocalDateTime.of(slot.getSlotDate(), slot.getStartTime()).isAfter(LocalDateTime.now()))
                .map(SlotDto::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SlotDto> getMySlots(Long userId) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
        return slotRepository
                .findByDoctorIdAndSlotDateGreaterThanEqualOrderBySlotDateAscStartTimeAsc(
                        doctor.getId(), LocalDate.now().minusDays(1))
                .stream()
                .map(SlotDto::from)
                .toList();
    }

    @Transactional
    public SlotDto addSlot(Long userId, SlotRequest req) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));

        if (!req.endTime().isAfter(req.startTime())) {
            throw new BadRequestException("Slot end time must be after start time");
        }
        LocalDateTime startDateTime = LocalDateTime.of(req.slotDate(), req.startTime());
        if (!startDateTime.isAfter(LocalDateTime.now())) {
            throw new BadRequestException("Availability slot must be scheduled in the future");
        }
        if (slotRepository.existsOverlappingSlot(doctor.getId(), req.slotDate(), req.startTime(), req.endTime())) {
            throw new ConflictException("This time slot overlaps with an existing availability slot");
        }

        DoctorAvailabilitySlot slot = new DoctorAvailabilitySlot();
        slot.setDoctor(doctor);
        slot.setSlotDate(req.slotDate());
        slot.setStartTime(req.startTime());
        slot.setEndTime(req.endTime());
        slot.setAvailable(true);
        return SlotDto.from(slotRepository.save(slot));
    }

    @Transactional
    public void deleteSlot(Long userId, Long slotId) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
        DoctorAvailabilitySlot slot = slotRepository.findById(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Availability slot not found"));
        if (!slot.getDoctor().getId().equals(doctor.getId())) {
            throw new ForbiddenException("Cannot remove another doctor's availability slot");
        }
        if (!slot.isAvailable()) {
            throw new ConflictException("Cannot remove a slot that is currently reserved by an appointment");
        }
        slotRepository.delete(slot);
    }
}
