package com.tranhongduc2k4.zenbooking.module.schedule.dto;

import com.tranhongduc2k4.zenbooking.module.schedule.entity.OverrideStatus;
import com.tranhongduc2k4.zenbooking.module.schedule.entity.OverrideType;
import com.tranhongduc2k4.zenbooking.module.schedule.entity.ShiftType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScheduleOverrideResponse {
    private Long id;
    private Long doctorId;
    private String doctorName;
    private String specialty;
    private LocalDate workDate;
    private ShiftType shiftType;
    private String shiftDisplayName;
    private OverrideType overrideType;
    private OverrideStatus status;
    private String reason;
    private String adminNote;
    private String requestedByName;
    private String reviewedByName;
    private LocalDateTime createdAt;
}
