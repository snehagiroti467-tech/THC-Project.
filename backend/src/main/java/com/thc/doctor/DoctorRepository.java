package com.thc.doctor;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface DoctorRepository extends JpaRepository<Doctor, Long> {
    Optional<Doctor> findByUserId(Long userId);
    boolean existsByMedicalLicenseIdIgnoreCase(String medicalLicenseId);
    long countByVerificationStatus(VerificationStatus status);

    @Query("""
            SELECT d FROM Doctor d JOIN d.user u
            WHERE u.active = true
              AND (:verifiedOnly = false OR d.verificationStatus = 'VERIFIED')
              AND (:specialization IS NULL OR LOWER(d.specialization) LIKE LOWER(CONCAT('%', :specialization, '%')))
              AND (:maxFee IS NULL OR d.consultationFee <= :maxFee)
              AND (:query IS NULL OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :query, '%'))
                   OR LOWER(d.specialization) LIKE LOWER(CONCAT('%', :query, '%')))
            ORDER BY d.verificationStatus ASC, u.fullName ASC
            """)
    List<Doctor> searchDoctors(
            @Param("specialization") String specialization,
            @Param("query") String query,
            @Param("maxFee") BigDecimal maxFee,
            @Param("verifiedOnly") boolean verifiedOnly
    );
}
