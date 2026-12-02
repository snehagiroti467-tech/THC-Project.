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
import com.thc.user.User;
import com.thc.user.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class DoctorService {

    private final DoctorRepository doctorRepository;
    private final DoctorAvailabilitySlotRepository slotRepository;
    private final UserRepository userRepository;
    private final FeePolicyRepository feePolicyRepository;
    private final MongoTemplate mongoTemplate;
    private final AuditService auditService;

    public DoctorService(
            DoctorRepository doctorRepository,
            DoctorAvailabilitySlotRepository slotRepository,
            UserRepository userRepository,
            FeePolicyRepository feePolicyRepository,
            MongoTemplate mongoTemplate,
            AuditService auditService) {
        this.doctorRepository = doctorRepository;
        this.slotRepository = slotRepository;
        this.userRepository = userRepository;
        this.feePolicyRepository = feePolicyRepository;
        this.mongoTemplate = mongoTemplate;
        this.auditService = auditService;
    }

    public List<DoctorDto> searchDoctors(String specialization, String query, BigDecimal maxFee, boolean verifiedOnly) {
        List<Criteria> criteria = new ArrayList<>();
        criteria.add(Criteria.where("userActive").is(true));
        if (verifiedOnly) {
            criteria.add(Criteria.where("verificationStatus").is(VerificationStatus.VERIFIED));
        }
        if (specialization != null && !specialization.isBlank()) {
            criteria.add(Criteria.where("specialization").regex(Pattern.quote(specialization.trim()), "i"));
        }
        if (maxFee != null) {
            criteria.add(Criteria.where("consultationFee").lte(maxFee));
        }
        if (query != null && !query.isBlank()) {
            String quoted = Pattern.quote(query.trim());
            criteria.add(new Criteria().orOperator(
                    Criteria.where("fullName").regex(quoted, "i"),
                    Criteria.where("specialization").regex(quoted, "i")
            ));
        }
        Query mongoQuery = new Query(new Criteria().andOperator(criteria.toArray(new Criteria[0])))
                .with(Sort.by(Sort.Order.asc("verificationStatus"), Sort.Order.asc("fullName")));
        return mongoTemplate.find(mongoQuery, Doctor.class).stream().map(DoctorDto::from).toList();
    }

    public DoctorDto getDoctorById(String doctorId) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        return DoctorDto.from(doctor);
    }

    public DoctorDto getMyProfile(String userId) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
        return DoctorDto.from(doctor);
    }

    public DoctorDto updateMyProfile(String userId, DoctorProfileUpdateRequest req) {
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

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));
        user.setFullName(req.fullName().trim());
        user.setPhone(req.phone() == null ? null : req.phone().trim());
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);

        doctor.setFullName(user.getFullName());
        doctor.setPhone(user.getPhone());
        doctor.setSpecialization(req.specialization().trim());
        doctor.setMedicalLicenseId(licenseId);
        doctor.setConsultationFee(req.consultationFee());
        doctor.setYearsExperience(req.yearsExperience());
        doctor.setQualifications(req.qualifications());
        doctor.setBio(req.bio());
        doctor.setUpdatedAt(Instant.now());

        Doctor saved = doctorRepository.save(doctor);
        auditService.record(userId, saved.getEmail(), "DOCTOR_PROFILE_UPDATED", "DOCTOR",
                saved.getId(), "Updated specialization=" + saved.getSpecialization());
        return DoctorDto.from(saved);
    }

    public List<SlotDto> getAvailableSlots(String doctorId, LocalDate fromDate) {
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

    public List<SlotDto> getMySlots(String userId) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
        return slotRepository
                .findByDoctorIdAndSlotDateGreaterThanEqualOrderBySlotDateAscStartTimeAsc(
                        doctor.getId(), LocalDate.now().minusDays(1))
                .stream()
                .map(SlotDto::from)
                .toList();
    }

    public SlotDto addSlot(String userId, SlotRequest req) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));

        if (!req.endTime().isAfter(req.startTime())) {
            throw new BadRequestException("Slot end time must be after start time");
        }
        LocalDateTime startDateTime = LocalDateTime.of(req.slotDate(), req.startTime());
        if (!startDateTime.isAfter(LocalDateTime.now())) {
            throw new BadRequestException("Availability slot must be scheduled in the future");
        }

        Query overlapQuery = new Query(new Criteria().andOperator(
                Criteria.where("doctorId").is(doctor.getId()),
                Criteria.where("slotDate").is(req.slotDate()),
                Criteria.where("startTime").lt(req.endTime()),
                Criteria.where("endTime").gt(req.startTime())
        ));
        if (mongoTemplate.exists(overlapQuery, DoctorAvailabilitySlot.class)) {
            throw new ConflictException("This time slot overlaps with an existing availability slot");
        }

        DoctorAvailabilitySlot slot = new DoctorAvailabilitySlot();
        slot.setDoctorId(doctor.getId());
        slot.setSlotDate(req.slotDate());
        slot.setStartTime(req.startTime());
        slot.setEndTime(req.endTime());
        slot.setAvailable(true);
        return SlotDto.from(slotRepository.save(slot));
    }

    public void deleteSlot(String userId, String slotId) {
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor profile not found"));
        DoctorAvailabilitySlot slot = slotRepository.findById(slotId)
                .orElseThrow(() -> new ResourceNotFoundException("Availability slot not found"));
        if (!slot.getDoctorId().equals(doctor.getId())) {
            throw new ForbiddenException("Cannot remove another doctor's availability slot");
        }
        if (!slot.isAvailable()) {
            throw new ConflictException("Cannot remove a slot that is currently reserved by an appointment");
        }
        slotRepository.delete(slot);
    }
}
