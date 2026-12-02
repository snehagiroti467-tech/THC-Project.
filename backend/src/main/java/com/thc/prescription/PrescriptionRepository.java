package com.thc.prescription;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface PrescriptionRepository extends MongoRepository<Prescription, String> {
    List<Prescription> findByPatientUserIdOrderByIssuedAtDesc(String userId);
    List<Prescription> findByDoctorUserIdOrderByIssuedAtDesc(String userId);
    List<Prescription> findByConsultationIdOrderByIssuedAtDesc(String consultationId);
    List<Prescription> findAllByOrderByIssuedAtDesc();
}
