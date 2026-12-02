package com.thc.config;

import com.thc.admin.FeePolicy;
import com.thc.admin.FeePolicyRepository;
import com.thc.doctor.Doctor;
import com.thc.doctor.DoctorAvailabilitySlot;
import com.thc.doctor.DoctorAvailabilitySlotRepository;
import com.thc.doctor.DoctorRepository;
import com.thc.doctor.VerificationStatus;
import com.thc.patient.Patient;
import com.thc.patient.PatientRepository;
import com.thc.security.Role;
import com.thc.user.User;
import com.thc.user.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final DoctorRepository doctorRepository;
    private final DoctorAvailabilitySlotRepository slotRepository;
    private final PatientRepository patientRepository;
    private final FeePolicyRepository feePolicyRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean seedEnabled;

    public DataInitializer(
            UserRepository userRepository,
            DoctorRepository doctorRepository,
            DoctorAvailabilitySlotRepository slotRepository,
            PatientRepository patientRepository,
            FeePolicyRepository feePolicyRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.seed.enabled:true}") boolean seedEnabled) {
        this.userRepository = userRepository;
        this.doctorRepository = doctorRepository;
        this.slotRepository = slotRepository;
        this.patientRepository = patientRepository;
        this.feePolicyRepository = feePolicyRepository;
        this.passwordEncoder = passwordEncoder;
        this.seedEnabled = seedEnabled;
    }

    @Override
    public void run(String... args) {
        if (!seedEnabled || userRepository.count() > 0) {
            return;
        }

        if (feePolicyRepository.findFirstByActiveTrueOrderByIdDesc().isEmpty()) {
            FeePolicy policy = new FeePolicy();
            policy.setPolicyName("Default Telehealth Policy 2026");
            policy.setTaxRatePercent(new BigDecimal("5.00"));
            policy.setServiceChargeFlat(new BigDecimal("25.00"));
            policy.setMinConsultationFee(new BigDecimal("100.00"));
            policy.setMaxConsultationFee(new BigDecimal("10000.00"));
            policy.setActive(true);
            feePolicyRepository.save(policy);
        }

        String demoHash = passwordEncoder.encode("ThcDemo@2026");

        User admin = createUser("admin@telehealth.in", "System Administrator", "+91-9810000001", Role.ADMIN, demoHash);

        seedDoctor("Dr. Ananya Sharma", "cardio@telehealth.in", "+91-9810000101", demoHash,
                "Cardiology", "MCI-DL-2019-4412", new BigDecimal("850.00"), 11,
                "MD, DM (Cardiology) - AIIMS", "Senior consultant cardiologist specializing in preventive heart care and hypertension.", admin.getId());

        seedDoctor("Dr. Rohan Verma", "derma@telehealth.in", "+91-9810000102", demoHash,
                "Dermatology", "MCI-UP-2020-7731", new BigDecimal("650.00"), 8,
                "MBBS, MD (Dermatology)", "Clinical dermatologist treating eczema, acne, and pediatric skin conditions.", admin.getId());

        seedDoctor("Dr. Meera Nair", "general@telehealth.in", "+91-9810000103", demoHash,
                "General Medicine", "MCI-KA-2017-2209", new BigDecimal("500.00"), 14,
                "MBBS, MD (Internal Medicine)", "Primary care physician focused on acute infections, metabolic health, and chronic disease management.", admin.getId());

        seedDoctor("Dr. Kabir Malhotra", "pedia@telehealth.in", "+91-9810000104", demoHash,
                "Pediatrics", "MCI-MH-2021-5188", new BigDecimal("700.00"), 7,
                "MBBS, DCH, DNB (Pediatrics)", "Child health specialist covering developmental milestones, nutrition, and acute pediatric care.", admin.getId());

        User patientUser = createUser("patient@telehealth.in", "Aarav Kulkarni", "+91-9810000201", Role.PATIENT, demoHash);
        Patient patient = new Patient();
        patient.setUserId(patientUser.getId());
        patient.setFullName(patientUser.getFullName());
        patient.setEmail(patientUser.getEmail());
        patient.setPhone(patientUser.getPhone());
        patient.setDateOfBirth(LocalDate.of(1996, 5, 14));
        patient.setGender("MALE");
        patient.setBloodGroup("O+");
        patient.setAddress("Indirapuram, Ghaziabad, UP");
        patient.setAllergies("Penicillin (mild rash)");
        patient.setMedicalHistory("Seasonal allergic rhinitis");
        patient.setEmergencyContactName("Priya Kulkarni");
        patient.setEmergencyContactPhone("+91-9810000202");
        patient.setEmergencyContactRelation("Spouse");
        patientRepository.save(patient);
    }

    private User createUser(String email, String name, String phone, Role role, String passwordHash) {
        User u = new User();
        u.setEmail(email);
        u.setFullName(name);
        u.setPhone(phone);
        u.setRole(role);
        u.setPasswordHash(passwordHash);
        u.setActive(true);
        return userRepository.save(u);
    }

    private void seedDoctor(
            String name, String email, String phone, String passwordHash,
            String specialization, String licenseId, BigDecimal fee, int experience,
            String qualifications, String bio, String adminId) {
        User u = createUser(email, name, phone, Role.DOCTOR, passwordHash);
        Doctor d = new Doctor();
        d.setUserId(u.getId());
        d.setFullName(u.getFullName());
        d.setEmail(u.getEmail());
        d.setPhone(u.getPhone());
        d.setUserActive(true);
        d.setSpecialization(specialization);
        d.setMedicalLicenseId(licenseId);
        d.setConsultationFee(fee);
        d.setYearsExperience(experience);
        d.setQualifications(qualifications);
        d.setBio(bio);
        d.setVerificationStatus(VerificationStatus.VERIFIED);
        d.setVerifiedByUserId(adminId);
        d.setVerifiedAt(Instant.now());
        Doctor saved = doctorRepository.save(d);

        LocalTime[][] windows = {
                {LocalTime.of(10, 0), LocalTime.of(10, 30)},
                {LocalTime.of(11, 30), LocalTime.of(12, 0)},
                {LocalTime.of(15, 0), LocalTime.of(15, 30)},
                {LocalTime.of(17, 0), LocalTime.of(17, 30)}
        };
        for (int day = 1; day <= 7; day++) {
            LocalDate date = LocalDate.now().plusDays(day);
            for (LocalTime[] w : windows) {
                DoctorAvailabilitySlot slot = new DoctorAvailabilitySlot();
                slot.setDoctorId(saved.getId());
                slot.setSlotDate(date);
                slot.setStartTime(w[0]);
                slot.setEndTime(w[1]);
                slot.setAvailable(true);
                slotRepository.save(slot);
            }
        }
    }
}
