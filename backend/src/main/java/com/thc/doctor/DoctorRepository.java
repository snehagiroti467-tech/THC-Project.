package com.thc.doctor;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface DoctorRepository extends MongoRepository<Doctor, String> {
    Optional<Doctor> findByUserId(String userId);
    boolean existsByMedicalLicenseIdIgnoreCase(String medicalLicenseId);
    long countByVerificationStatus(VerificationStatus status);
}
