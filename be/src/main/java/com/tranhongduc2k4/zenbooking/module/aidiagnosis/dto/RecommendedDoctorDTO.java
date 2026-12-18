package com.tranhongduc2k4.zenbooking.module.aidiagnosis.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendedDoctorDTO {
    private Long doctorId;
    private String fullName;
    private String specialty;
    private String matchReason;
    private boolean onCallToday;
    private LocalDate nextAvailableDate;
    private String nextAvailableTime;
    private String nextShiftLabel;
}
