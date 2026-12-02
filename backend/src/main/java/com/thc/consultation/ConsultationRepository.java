package com.thc.consultation;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface ConsultationRepository extends MongoRepository<Consultation, String> {
    Optional<Consultation> findByAppointmentId(String appointmentId);
    Optional<Consultation> findByRoomToken(String roomToken);
    List<Consultation> findByPatientUserIdOrderByCreatedAtDesc(String userId);
    List<Consultation> findByDoctorUserIdOrderByCreatedAtDesc(String userId);
    List<Consultation> findAllByOrderByCreatedAtDesc();
}
