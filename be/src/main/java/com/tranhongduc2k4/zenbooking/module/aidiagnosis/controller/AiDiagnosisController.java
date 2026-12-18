package com.tranhongduc2k4.zenbooking.module.aidiagnosis.controller;

import com.tranhongduc2k4.zenbooking.common.security.CustomUserDetails;
import com.tranhongduc2k4.zenbooking.module.aidiagnosis.dto.AiDiagnosisHistoryDTO;
import com.tranhongduc2k4.zenbooking.module.aidiagnosis.dto.AiDiagnosisRequest;
import com.tranhongduc2k4.zenbooking.module.aidiagnosis.dto.AiDiagnosisResponse;
import com.tranhongduc2k4.zenbooking.module.aidiagnosis.service.AiDiagnosisService;
import com.tranhongduc2k4.zenbooking.module.user.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/ai-diagnosis")
@RequiredArgsConstructor
public class AiDiagnosisController {

    private final AiDiagnosisService aiDiagnosisService;

    @PostMapping("/analyze")
    public ResponseEntity<AiDiagnosisResponse> analyze(
            @RequestBody AiDiagnosisRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        User currentUser = userDetails != null ? userDetails.getUser() : null;
        return ResponseEntity.ok(aiDiagnosisService.analyze(request, currentUser));
    }

    @GetMapping("/history")
    public ResponseEntity<List<AiDiagnosisHistoryDTO>> getHistory(
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        User currentUser = userDetails != null ? userDetails.getUser() : null;
        return ResponseEntity.ok(aiDiagnosisService.getHistory(currentUser));
    }

    @DeleteMapping("/history/{id}")
    public ResponseEntity<Map<String, String>> deleteHistory(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        User currentUser = userDetails != null ? userDetails.getUser() : null;
        aiDiagnosisService.deleteHistory(id, currentUser);
        return ResponseEntity.ok(Map.of("message", "Đã xóa lịch sử chẩn đoán AI!"));
    }
}
