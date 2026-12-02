package com.thc.doctor;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.LocalDate;
import java.util.List;

public interface DoctorAvailabilitySlotRepository extends MongoRepository<DoctorAvailabilitySlot, String> {

    List<DoctorAvailabilitySlot> findByDoctorIdAndSlotDateGreaterThanEqualOrderBySlotDateAscStartTimeAsc(
            String doctorId, LocalDate fromDate);

    List<DoctorAvailabilitySlot> findByDoctorIdAndAvailableTrueAndSlotDateGreaterThanEqualOrderBySlotDateAscStartTimeAsc(
            String doctorId, LocalDate fromDate);
}
