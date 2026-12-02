package com.thc.appointment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    List<Appointment> findByPatientUserIdOrderByScheduledStartDesc(Long userId);

    List<Appointment> findByDoctorUserIdOrderByScheduledStartDesc(Long userId);

    List<Appointment> findAllByOrderByScheduledStartDesc();

    boolean existsByDoctorUserIdAndPatientId(Long doctorUserId, Long patientId);

    @Query("""
            SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END
            FROM Appointment a
            WHERE a.doctor.id = :doctorId
              AND a.status IN ('PENDING_PAYMENT', 'CONFIRMED')
              AND a.scheduledStart < :requestedEnd
              AND a.scheduledEnd > :requestedStart
            """)
    boolean existsActiveDoctorConflict(
            @Param("doctorId") Long doctorId,
            @Param("requestedStart") LocalDateTime requestedStart,
            @Param("requestedEnd") LocalDateTime requestedEnd
    );

    @Query("""
            SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END
            FROM Appointment a
            WHERE a.patient.id = :patientId
              AND a.status IN ('PENDING_PAYMENT', 'CONFIRMED')
              AND a.scheduledStart < :requestedEnd
              AND a.scheduledEnd > :requestedStart
            """)
    boolean existsActivePatientConflict(
            @Param("patientId") Long patientId,
            @Param("requestedStart") LocalDateTime requestedStart,
            @Param("requestedEnd") LocalDateTime requestedEnd
    );
}
