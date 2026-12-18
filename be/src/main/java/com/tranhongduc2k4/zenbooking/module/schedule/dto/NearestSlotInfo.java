package com.tranhongduc2k4.zenbooking.module.schedule.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NearestSlotInfo {
    private boolean onCallToday;
    private LocalDate nextAvailableDate;
    private String nextAvailableTime;
    private String nextShiftLabel;
}
