package com.tranhongduc2k4.zenbooking.module.schedule.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WeeklyScheduleSaveRequest {
    @NotNull(message = "Danh sách ca làm không được để trống")
    @Valid
    private List<WeeklyShiftItemDTO> shifts;
}
