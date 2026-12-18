package com.tranhongduc2k4.zenbooking.module.schedule.dto;

import com.tranhongduc2k4.zenbooking.module.schedule.entity.ShiftType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EffectiveShiftDTO {
    private ShiftType shiftType;
    private String displayName;
    private String startTime;
    private String endTime;
    private boolean onCall;
    private String source; // WEEKLY, EXTRA_SHIFT, ON_CALL_DUTY
    private List<String> slots;
}
