package com.tranhongduc2k4.zenbooking.module.schedule.dto;

import com.tranhongduc2k4.zenbooking.module.schedule.entity.OverrideStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ScheduleOverrideReviewRequest {
    @NotNull(message = "Trạng thái duyệt không được để trống")
    private OverrideStatus status;

    private String adminNote;
}
