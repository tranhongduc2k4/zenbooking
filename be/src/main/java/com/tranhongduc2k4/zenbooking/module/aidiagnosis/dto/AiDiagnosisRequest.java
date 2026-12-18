package com.tranhongduc2k4.zenbooking.module.aidiagnosis.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiDiagnosisRequest {
    private String symptomsText;
    private List<String> selectedSymptoms;
    private String toothArea;
    private Integer painLevel; // 1 - 10
    private String duration;
    private String imageBase64;
    private String imageMimeType;
}
