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
public class AiDiagnosisResponse {
    private Long id;
    private String urgencyLevel; // LOW, MEDIUM, HIGH, EMERGENCY
    private String urgencyLabel;
    private String urgencyExplanation;
    private List<PossibleConditionDTO> possibleConditions;
    private String recommendedSpecialty;
    private List<RecommendedDoctorDTO> recommendedDoctors;
    private List<RecommendedServiceDTO> recommendedServices;
    private String overallAdvice;
    private List<String> possibleCauses;
    private List<String> painReliefTips;
    private List<String> homeCareAdvice;
    private List<String> thingsToAvoid;
    private List<String> beforeVisitTips;
    private List<String> redFlags;
    private String allergyWarning;
    private String bookingSummaryNote;
    private String disclaimer;
    private String aiSource; // GEMINI or RULE_BASED_FALLBACK
    private boolean hasImage;
    private LocalDateTime createdAt;
}
