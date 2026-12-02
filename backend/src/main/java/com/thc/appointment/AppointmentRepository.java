package com.thc.appointment;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface AppointmentRepository extends MongoRepository<Appointment, String> {
    List<Appointment> findByPatientUserIdOrderByScheduledStartDesc(String userId);
    List<Appointment> findByDoctorUserIdOrderByScheduledStartDesc(String userId);
    List<Appointment> findAllByOrderByScheduledStartDesc();
    boolean existsByDoctorUserIdAndPatientId(String doctorUserId, String patientId);
}
