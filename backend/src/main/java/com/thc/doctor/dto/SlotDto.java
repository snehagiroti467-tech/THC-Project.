package com.thc.doctor.dto;

import com.thc.doctor.DoctorAvailabilitySlot;
import java.time.LocalDate;
import java.time.LocalTime;

public record SlotDto(
        Long id,
        Long doctorId,
        LocalDate slotDate,
        LocalTime startTime,
        LocalTime endTime,
        boolean available
) {
    public static SlotDto from(DoctorAvailabilitySlot slot) {
        return new SlotDto(
                slot.getId(),
                slot.getDoctor().getId(),
                slot.getSlotDate(),
                slot.getStartTime(),
                slot.getEndTime(),
                slot.isAvailable()
        );
    }
}
