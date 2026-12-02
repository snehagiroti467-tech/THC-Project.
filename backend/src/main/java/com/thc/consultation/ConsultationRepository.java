package com.thc.consultation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConsultationRepository extends JpaRepository<Consultation, Long> {
    Optional<Consultation> findByAppointmentId(Long appointmentId);
    Optional<Consultation> findByRoomToken(String roomToken);
    List<Consultation> findByAppointmentPatientUserIdOrderByCreatedAtDesc(Long userId);
    List<Consultation> findByAppointmentDoctorUserIdOrderByCreatedAtDesc(Long userId);
}
