package com.tranhongduc2k4.zenbooking.module.aidiagnosis.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tranhongduc2k4.zenbooking.common.exception.CustomException;
import com.tranhongduc2k4.zenbooking.module.aidiagnosis.dto.*;
import com.tranhongduc2k4.zenbooking.module.aidiagnosis.entity.AiDiagnosisRecord;
import com.tranhongduc2k4.zenbooking.module.aidiagnosis.repository.AiDiagnosisRepository;
import com.tranhongduc2k4.zenbooking.module.catalog.entity.DentalService;
import com.tranhongduc2k4.zenbooking.module.catalog.repository.DentalServiceRepository;
import com.tranhongduc2k4.zenbooking.module.schedule.dto.NearestSlotInfo;
import com.tranhongduc2k4.zenbooking.module.schedule.service.DoctorScheduleService;
import com.tranhongduc2k4.zenbooking.module.user.entity.Role;
import com.tranhongduc2k4.zenbooking.module.user.entity.User;
import com.tranhongduc2k4.zenbooking.module.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AiDiagnosisServiceImpl implements AiDiagnosisService {

    private static final String MEDICAL_DISCLAIMER =
            "Kết quả từ trợ lý AI chỉ mang tính chất sàng lọc tham khảo ban đầu, không thay thế chẩn đoán y khoa trực tiếp của Bác sĩ Răng Hàm Mặt.";

    private final GeminiDentalClient geminiClient;
    private final DentalFallbackAnalyzer fallbackAnalyzer;
    private final AiDiagnosisRepository diagnosisRepository;
    private final DentalServiceRepository serviceRepository;
    private final UserRepository userRepository;
    private final DoctorScheduleService scheduleService;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public AiDiagnosisResponse analyze(AiDiagnosisRequest request, User currentUser) {
        boolean hasSymptoms = request.getSelectedSymptoms() != null && !request.getSelectedSymptoms().isEmpty();
        boolean hasText = request.getSymptomsText() != null && !request.getSymptomsText().isBlank();
        boolean hasImage = request.getImageBase64() != null && !request.getImageBase64().isBlank();

        if (!hasSymptoms && !hasText && !hasImage) {
            throw new CustomException(HttpStatus.BAD_REQUEST,
                    "Vui lòng chọn ít nhất một triệu chứng, nhập mô tả hoặc tải ảnh răng để AI phân tích!");
        }

        List<DentalService> activeServices = serviceRepository.findByIsActiveTrueOrderByIdAsc();
        List<User> doctors = userRepository.findByRoleOrderByIdAsc(Role.DOCTOR);

        String patientAllergies = (currentUser != null && currentUser.getAllergies() != null && !currentUser.getAllergies().isBlank())
                ? currentUser.getAllergies().trim()
                : null;

        RawTriageResult raw;
        if (geminiClient.isConfigured()) {
            try {
                raw = geminiClient.analyze(request, activeServices, doctors, patientAllergies);
            } catch (CustomException ce) {
                throw ce;
            } catch (Exception ex) {
                log.warn("Gemini AI gặp lỗi ({}), tự động chuyển sang bộ sàng lọc dự phòng: {}",
                        ex.getMessage(), ex.getClass().getSimpleName());
                raw = fallbackAnalyzer.analyze(request);
            }
        } else {
            raw = fallbackAnalyzer.analyze(request);
        }

        String allergyWarning = patientAllergies != null
                ? "Hồ sơ của bạn có ghi nhận tiền sử dị ứng: " + patientAllergies + ". Hãy thông báo rõ với bác sĩ trước khi dùng thuốc tê, thuốc giảm đau hoặc vật liệu nha khoa."
                : null;

        boolean urgent = "HIGH".equals(raw.getUrgencyLevel()) || "EMERGENCY".equals(raw.getUrgencyLevel());

        List<RecommendedServiceDTO> matchedServices = matchServices(raw.getRecommendedServiceCodes(), activeServices);
        List<RecommendedDoctorDTO> matchedDoctors = matchAndRankDoctors(raw, doctors, urgent);

        String summaryNote = (raw.getBookingSummaryNote() != null && !raw.getBookingSummaryNote().isBlank())
                ? raw.getBookingSummaryNote()
                : buildDefaultBookingNote(request, raw);

        LocalDateTime createdAt = LocalDateTime.now();
        Long savedId = null;

        if (currentUser != null) {
            RecommendedDoctorDTO topDoctor = matchedDoctors.isEmpty() ? null : matchedDoctors.get(0);
            AiDiagnosisRecord record = AiDiagnosisRecord.builder()
                    .patient(currentUser)
                    .symptomsText(request.getSymptomsText())
                    .selectedSymptoms(toJsonSafe(request.getSelectedSymptoms()))
                    .toothArea(request.getToothArea())
                    .painLevel(request.getPainLevel())
                    .duration(request.getDuration())
                    .hasImage(hasImage)
                    .urgencyLevel(raw.getUrgencyLevel())
                    .urgencyLabel(raw.getUrgencyLabel())
                    .possibleConditionsJson(toJsonSafe(raw.getPossibleConditions()))
                    .recommendedSpecialty(raw.getRecommendedSpecialty())
                    .recommendedServicesJson(toJsonSafe(matchedServices))
                    .recommendedDoctorId(topDoctor != null ? topDoctor.getDoctorId() : null)
                    .recommendedDoctorName(topDoctor != null ? topDoctor.getFullName() : null)
                    .advice(raw.getHomeCareAdvice() != null ? String.join("\n", raw.getHomeCareAdvice()) : null)
                    .overallAdvice(raw.getOverallAdvice())
                    .possibleCausesJson(toJsonSafe(raw.getPossibleCauses()))
                    .painReliefTipsJson(toJsonSafe(raw.getPainReliefTips()))
                    .thingsToAvoidJson(toJsonSafe(raw.getThingsToAvoid()))
                    .beforeVisitTipsJson(toJsonSafe(raw.getBeforeVisitTips()))
                    .bookingSummaryNote(summaryNote)
                    .aiSource(raw.getAiSource())
                    .build();

            AiDiagnosisRecord saved = diagnosisRepository.save(record);
            savedId = saved.getId();
            createdAt = saved.getCreatedAt();
        }

        return AiDiagnosisResponse.builder()
                .id(savedId)
                .urgencyLevel(raw.getUrgencyLevel())
                .urgencyLabel(raw.getUrgencyLabel())
                .urgencyExplanation(raw.getUrgencyExplanation())
                .possibleConditions(raw.getPossibleConditions())
                .recommendedSpecialty(raw.getRecommendedSpecialty())
                .recommendedDoctors(matchedDoctors)
                .recommendedServices(matchedServices)
                .overallAdvice(raw.getOverallAdvice())
                .possibleCauses(raw.getPossibleCauses())
                .painReliefTips(raw.getPainReliefTips())
                .homeCareAdvice(raw.getHomeCareAdvice())
                .thingsToAvoid(raw.getThingsToAvoid())
                .beforeVisitTips(raw.getBeforeVisitTips())
                .redFlags(raw.getRedFlags())
                .allergyWarning(allergyWarning)
                .bookingSummaryNote(summaryNote)
                .disclaimer(MEDICAL_DISCLAIMER)
                .aiSource(raw.getAiSource())
                .hasImage(hasImage)
                .createdAt(createdAt)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AiDiagnosisHistoryDTO> getHistory(User currentUser) {
        if (currentUser == null) {
            throw new CustomException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập để xem lịch sử chẩn đoán!");
        }
        return diagnosisRepository.findByPatientIdOrderByCreatedAtDesc(currentUser.getId()).stream()
                .map(rec -> AiDiagnosisHistoryDTO.builder()
                        .id(rec.getId())
                        .symptomsText(rec.getSymptomsText())
                        .selectedSymptoms(fromJsonSafe(rec.getSelectedSymptoms(), new TypeReference<>() {}))
                        .toothArea(rec.getToothArea())
                        .painLevel(rec.getPainLevel())
                        .duration(rec.getDuration())
                        .hasImage(Boolean.TRUE.equals(rec.getHasImage()))
                        .urgencyLevel(rec.getUrgencyLevel())
                        .urgencyLabel(rec.getUrgencyLabel())
                        .possibleConditions(fromJsonSafe(rec.getPossibleConditionsJson(), new TypeReference<>() {}))
                        .recommendedSpecialty(rec.getRecommendedSpecialty())
                        .recommendedServices(fromJsonSafe(rec.getRecommendedServicesJson(), new TypeReference<>() {}))
                        .recommendedDoctorId(rec.getRecommendedDoctorId())
                        .recommendedDoctorName(rec.getRecommendedDoctorName())
                        .advice(rec.getAdvice())
                        .overallAdvice(rec.getOverallAdvice())
                        .possibleCauses(fromJsonSafe(rec.getPossibleCausesJson(), new TypeReference<>() {}))
                        .painReliefTips(fromJsonSafe(rec.getPainReliefTipsJson(), new TypeReference<>() {}))
                        .homeCareAdvice(splitLines(rec.getAdvice()))
                        .thingsToAvoid(fromJsonSafe(rec.getThingsToAvoidJson(), new TypeReference<>() {}))
                        .beforeVisitTips(fromJsonSafe(rec.getBeforeVisitTipsJson(), new TypeReference<>() {}))
                        .bookingSummaryNote(rec.getBookingSummaryNote())
                        .aiSource(rec.getAiSource())
                        .createdAt(rec.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void deleteHistory(Long id, User currentUser) {
        if (currentUser == null) {
            throw new CustomException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập!");
        }
        AiDiagnosisRecord record = diagnosisRepository.findById(id)
                .orElseThrow(() -> new CustomException(HttpStatus.NOT_FOUND, "Không tìm thấy bản ghi lịch sử chẩn đoán!"));

        if (record.getPatient() == null || !record.getPatient().getId().equals(currentUser.getId())) {
            throw new CustomException(HttpStatus.FORBIDDEN, "Bạn không có quyền xóa bản ghi chẩn đoán này!");
        }
        diagnosisRepository.delete(record);
    }

    private List<RecommendedServiceDTO> matchServices(List<String> recommendedCodes, List<DentalService> activeServices) {
        if (activeServices.isEmpty()) return Collections.emptyList();

        List<DentalService> selected = new ArrayList<>();
        if (recommendedCodes != null) {
            for (String code : recommendedCodes) {
                activeServices.stream()
                        .filter(s -> s.getCode() != null && s.getCode().equalsIgnoreCase(code.trim()))
                        .findFirst()
                        .ifPresent(s -> {
                            if (!selected.contains(s)) selected.add(s);
                        });
            }
        }
        if (selected.isEmpty()) {
            selected.add(activeServices.get(0));
        }

        return selected.stream()
                .map(s -> RecommendedServiceDTO.builder()
                        .serviceId(s.getId())
                        .code(s.getCode())
                        .name(s.getName())
                        .category(s.getCategory())
                        .price(s.getPrice())
                        .estimatedDurationMinutes(s.getEstimatedDurationMinutes())
                        .build())
                .collect(Collectors.toList());
    }

    private List<RecommendedDoctorDTO> matchAndRankDoctors(RawTriageResult raw, List<User> doctors, boolean urgent) {
        if (doctors.isEmpty()) return Collections.emptyList();

        List<String> keywords = new ArrayList<>();
        if (raw.getSpecialtyKeywords() != null) {
            for (String k : raw.getSpecialtyKeywords()) {
                keywords.add(normalize(k));
            }
        }
        if (raw.getRecommendedSpecialty() != null) {
            for (String part : raw.getRecommendedSpecialty().split("[&,/·]+")) {
                String p = normalize(part).trim();
                if (p.length() >= 3) keywords.add(p);
            }
        }

        record ScoredDoctor(User doctor, int score, String reason, NearestSlotInfo slotInfo) {}

        List<ScoredDoctor> scored = new ArrayList<>();
        for (User doc : doctors) {
            String specNorm = normalize(doc.getSpecialty() != null ? doc.getSpecialty() : "");
            int matchScore = 0;
            String matchedKw = null;

            for (String kw : keywords) {
                if (!kw.isBlank() && specNorm.contains(kw)) {
                    matchScore += 10;
                    if (matchedKw == null) matchedKw = kw;
                }
            }

            NearestSlotInfo slotInfo = scheduleService.findNearestAvailableSlotForDoctor(doc.getId(), urgent);
            if (urgent && slotInfo.isOnCallToday()) {
                matchScore += 5;
            }
            if (slotInfo.getNextAvailableDate() != null) {
                matchScore += 2;
            }

            String reason;
            if (matchedKw != null) {
                reason = "Phù hợp chuyên khoa (" + (doc.getSpecialty() != null ? doc.getSpecialty() : "Nha khoa") + ")"
                        + (urgent && slotInfo.isOnCallToday() ? " · Đang trực cấp cứu hôm nay" : "");
            } else if (urgent && slotInfo.isOnCallToday()) {
                reason = "Bác sĩ trực cấp cứu hôm nay, sẵn sàng tiếp nhận khám sớm";
            } else {
                reason = "Bác sĩ chuyên khoa giàu kinh nghiệm tại ZenBooking";
            }

            scored.add(new ScoredDoctor(doc, matchScore, reason, slotInfo));
        }

        scored.sort((a, b) -> {
            int cmp = Integer.compare(b.score(), a.score());
            if (cmp != 0) return cmp;
            // Tie-break by earliest available date
            if (a.slotInfo().getNextAvailableDate() != null && b.slotInfo().getNextAvailableDate() != null) {
                return a.slotInfo().getNextAvailableDate().compareTo(b.slotInfo().getNextAvailableDate());
            }
            return Long.compare(a.doctor().getId(), b.doctor().getId());
        });

        return scored.stream()
                .limit(3)
                .map(sd -> RecommendedDoctorDTO.builder()
                        .doctorId(sd.doctor().getId())
                        .fullName(sd.doctor().getFullName())
                        .specialty(sd.doctor().getSpecialty())
                        .matchReason(sd.reason())
                        .onCallToday(sd.slotInfo().isOnCallToday())
                        .nextAvailableDate(sd.slotInfo().getNextAvailableDate())
                        .nextAvailableTime(sd.slotInfo().getNextAvailableTime())
                        .nextShiftLabel(sd.slotInfo().getNextShiftLabel())
                        .build())
                .collect(Collectors.toList());
    }

    private String buildDefaultBookingNote(AiDiagnosisRequest req, RawTriageResult raw) {
        String syms = (req.getSelectedSymptoms() != null && !req.getSelectedSymptoms().isEmpty())
                ? String.join(", ", req.getSelectedSymptoms())
                : "Sàng lọc AI";
        return String.format("[Sàng lọc AI] %s · Chuyên khoa: %s", syms, raw.getRecommendedSpecialty());
    }

    private String normalize(String input) {
        if (input == null) return "";
        return Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D')
                .toLowerCase(Locale.ROOT);
    }

    private String toJsonSafe(Object obj) {
        if (obj == null) return null;
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return null;
        }
    }

    private List<String> splitLines(String text) {
        if (text == null || text.isBlank()) return Collections.emptyList();
        return Arrays.stream(text.split("\\r?\\n"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    private <T> List<T> fromJsonSafe(String json, TypeReference<List<T>> typeRef) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(json, typeRef);
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }
}
