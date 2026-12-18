package com.tranhongduc2k4.zenbooking.module.aidiagnosis.service;

import com.tranhongduc2k4.zenbooking.module.aidiagnosis.dto.PossibleConditionDTO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RawTriageResult {
    private String urgencyLevel;
    private String urgencyLabel;
    private String urgencyExplanation;
    private List<PossibleConditionDTO> possibleConditions;
    private String recommendedSpecialty;
    private List<String> specialtyKeywords;
    private List<String> recommendedServiceCodes;
    private String overallAdvice;
    private List<String> possibleCauses;
    private List<String> painReliefTips;
    private List<String> homeCareAdvice;
    private List<String> thingsToAvoid;
    private List<String> beforeVisitTips;
    private List<String> redFlags;
    private String bookingSummaryNote;
    private String aiSource;
}
