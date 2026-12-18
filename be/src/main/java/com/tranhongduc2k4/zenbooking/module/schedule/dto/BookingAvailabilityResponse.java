package com.tranhongduc2k4.zenbooking.module.schedule.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BookingAvailabilityResponse {
    private Long doctorId;
    private LocalDate date;
    private List<EffectiveShiftDTO> shifts;
    private List<String> workingSlots;
    private List<String> bookedSlots;
    private boolean hasShift;
    private boolean onCall;
    private boolean dayOff;
    private String dayOffReason;
}
