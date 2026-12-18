package com.tranhongduc2k4.zenbooking.module.schedule.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DoctorWeeklyScheduleResponse {
    private Long doctorId;
    private String doctorName;
    private String specialty;
    private List<WeeklyShiftItemDTO> shifts;
}
