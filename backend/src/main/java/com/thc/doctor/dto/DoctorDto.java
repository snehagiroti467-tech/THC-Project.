package com.thc.doctor.dto;

import com.thc.doctor.Doctor;
import com.thc.doctor.VerificationStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record DoctorDto(
        String id,
        String userId,
        String fullName,
        String email,
        String phone,
        String specialization,
        String medicalLicenseId,
        BigDecimal consultationFee,
        int yearsExperience,
        String qualifications,
        String bio,
        VerificationStatus verificationStatus,
        Instant verifiedAt
) {
    public static DoctorDto from(Doctor doctor) {
        return new DoctorDto(
                doctor.getId(),
                doctor.getUserId(),
                doctor.getFullName(),
                doctor.getEmail(),
                doctor.getPhone(),
                doctor.getSpecialization(),
                doctor.getMedicalLicenseId(),
                doctor.getConsultationFee(),
                doctor.getYearsExperience(),
                doctor.getQualifications(),
                doctor.getBio(),
                doctor.getVerificationStatus(),
                doctor.getVerifiedAt()
        );
    }
}
