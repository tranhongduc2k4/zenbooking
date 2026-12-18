package com.tranhongduc2k4.zenbooking.module.aidiagnosis.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiDiagnosisHistoryDTO {
    private Long id;
    private String symptomsText;
    private List<String> selectedSymptoms;
    private String toothArea;
    private Integer painLevel;
    private String duration;
    private boolean hasImage;
    private String urgencyLevel;
    private String urgencyLabel;
    private List<PossibleConditionDTO> possibleConditions;
    private String recommendedSpecialty;
    private List<RecommendedServiceDTO> recommendedServices;
    private Long recommendedDoctorId;
    private String recommendedDoctorName;
    private String advice;
    private String overallAdvice;
    private List<String> possibleCauses;
    private List<String> painReliefTips;
    private List<String> homeCareAdvice;
    private List<String> thingsToAvoid;
    private List<String> beforeVisitTips;
    private String bookingSummaryNote;
    private String aiSource;
    private LocalDateTime createdAt;
}
