package com.tranhongduc2k4.zenbooking.module.aidiagnosis.service;

import com.tranhongduc2k4.zenbooking.module.aidiagnosis.dto.AiDiagnosisHistoryDTO;
import com.tranhongduc2k4.zenbooking.module.aidiagnosis.dto.AiDiagnosisRequest;
import com.tranhongduc2k4.zenbooking.module.aidiagnosis.dto.AiDiagnosisResponse;
import com.tranhongduc2k4.zenbooking.module.user.entity.User;

import java.util.List;

public interface AiDiagnosisService {

    AiDiagnosisResponse analyze(AiDiagnosisRequest request, User currentUser);

    List<AiDiagnosisHistoryDTO> getHistory(User currentUser);

    void deleteHistory(Long id, User currentUser);
}
