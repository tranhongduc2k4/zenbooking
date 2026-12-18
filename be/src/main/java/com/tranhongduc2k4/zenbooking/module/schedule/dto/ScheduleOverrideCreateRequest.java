package com.tranhongduc2k4.zenbooking.module.schedule.dto;

import com.tranhongduc2k4.zenbooking.module.schedule.entity.OverrideType;
import com.tranhongduc2k4.zenbooking.module.schedule.entity.ShiftType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScheduleOverrideCreateRequest {
    private Long doctorId;

    @NotNull(message = "Ngày áp dụng không được để trống")
    private LocalDate workDate;

    private ShiftType shiftType;

    @NotNull(message = "Loại thay đổi lịch không được để trống")
    private OverrideType overrideType;

    private String reason;
}
