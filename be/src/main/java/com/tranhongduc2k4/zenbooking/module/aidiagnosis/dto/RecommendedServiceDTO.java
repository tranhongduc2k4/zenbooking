package com.tranhongduc2k4.zenbooking.module.aidiagnosis.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecommendedServiceDTO {
    private Long serviceId;
    private String code;
    private String name;
    private String category;
    private BigDecimal price;
    private Integer estimatedDurationMinutes;
}
