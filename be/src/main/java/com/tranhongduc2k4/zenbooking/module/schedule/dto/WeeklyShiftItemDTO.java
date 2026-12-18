package com.tranhongduc2k4.zenbooking.module.schedule.dto;

import com.tranhongduc2k4.zenbooking.module.schedule.entity.ShiftType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.DayOfWeek;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WeeklyShiftItemDTO {
    @NotNull(message = "Thứ trong tuần không được để trống")
    private DayOfWeek dayOfWeek;

    @NotNull(message = "Loại ca làm không được để trống")
    private ShiftType shiftType;

    @Builder.Default
    private Boolean onCall = false;

    @Builder.Default
    private Boolean active = true;

    private String note;
}
