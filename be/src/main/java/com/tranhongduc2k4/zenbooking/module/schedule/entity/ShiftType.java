package com.tranhongduc2k4.zenbooking.module.schedule.entity;

import lombok.Getter;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Getter
public enum ShiftType {
    MORNING(
            "Ca Sáng",
            "08:00",
            "12:00",
            List.of("08:00", "08:30", "09:00", "09:30", "10:00", "10:30", "11:00", "11:30")
    ),
    AFTERNOON(
            "Ca Chiều",
            "13:30",
            "17:30",
            List.of("13:30", "14:00", "14:30", "15:00", "15:30", "16:00", "16:30", "17:00")
    ),
    EVENING(
            "Ca Tối / Trực",
            "18:00",
            "20:30",
            List.of("18:00", "18:30", "19:00", "19:30", "20:00")
    );

    private final String displayName;
    private final String startTime;
    private final String endTime;
    private final List<String> timeSlots;

    ShiftType(String displayName, String startTime, String endTime, List<String> timeSlots) {
        this.displayName = displayName;
        this.startTime = startTime;
        this.endTime = endTime;
        this.timeSlots = timeSlots;
    }

    public boolean containsTime(String hhmm) {
        if (hhmm == null || hhmm.isBlank()) {
            return false;
        }
        String normalized = hhmm.trim();
        if (timeSlots.contains(normalized)) {
            return true;
        }
        try {
            LocalTime t = LocalTime.parse(normalized);
            LocalTime start = LocalTime.parse(startTime);
            LocalTime end = LocalTime.parse(endTime);
            return !t.isBefore(start) && t.isBefore(end);
        } catch (Exception e) {
            return false;
        }
    }

    public static Optional<ShiftType> fromTime(String hhmm) {
        for (ShiftType shift : values()) {
            if (shift.containsTime(hhmm)) {
                return Optional.of(shift);
            }
        }
        return Optional.empty();
    }
}
