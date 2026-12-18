package com.tranhongduc2k4.zenbooking.module.aidiagnosis.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tranhongduc2k4.zenbooking.common.exception.CustomException;
import com.tranhongduc2k4.zenbooking.module.aidiagnosis.dto.AiDiagnosisRequest;
import com.tranhongduc2k4.zenbooking.module.aidiagnosis.dto.PossibleConditionDTO;
import com.tranhongduc2k4.zenbooking.module.catalog.entity.DentalService;
import com.tranhongduc2k4.zenbooking.module.user.entity.User;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class GeminiDentalClient {

    private final ObjectMapper objectMapper;

    @Value("${ai.gemini.api-key:}")
    private String apiKey;

    @Value("${ai.gemini.model:gemini-2.5-flash}")
    private String model;

    @Value("${ai.gemini.base-url:https://generativelanguage.googleapis.com/v1beta/models}")
    private String baseUrl;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    public RawTriageResult analyze(
            AiDiagnosisRequest request,
            List<DentalService> clinicServices,
            List<User> clinicDoctors,
            String patientAllergies
    ) throws Exception {
        if (!isConfigured()) {
            throw new IllegalStateException("GEMINI_API_KEY chưa được cấu hình");
        }

        String prompt = buildPrompt(request, clinicServices, clinicDoctors, patientAllergies);

        List<Map<String, Object>> parts = new ArrayList<>();
        parts.add(Map.of("text", prompt));

        if (request.getImageBase64() != null && !request.getImageBase64().isBlank()) {
            String cleanBase64 = extractPureBase64(request.getImageBase64());
            byte[] decoded = Base64.getDecoder().decode(cleanBase64);
            if (decoded.length > 5 * 1024 * 1024) {
                throw new CustomException(HttpStatus.BAD_REQUEST, "Ảnh tải lên vượt quá dung lượng tối đa 5MB!");
            }
            String mime = (request.getImageMimeType() != null && !request.getImageMimeType().isBlank())
                    ? request.getImageMimeType()
                    : detectMimeType(request.getImageBase64());

            parts.add(Map.of(
                    "inline_data", Map.of(
                            "mime_type", mime,
                            "data", cleanBase64
                    )
            ));
        }

        Map<String, Object> bodyMap = Map.of(
                "contents", List.of(Map.of("parts", parts)),
                "generationConfig", Map.of(
                        "temperature", 0.25,
                        "responseMimeType", "application/json"
                )
        );

        String endpoint = String.format("%s/%s:generateContent?key=%s", baseUrl, model, apiKey.trim());
        String requestJson = objectMapper.writeValueAsString(bodyMap);

        HttpRequest httpRequest = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestJson))
                .build();

        HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            log.warn("Gemini API trả về mã {}: {}", response.statusCode(), response.body());
            throw new RuntimeException("Gemini API lỗi HTTP " + response.statusCode());
        }

        JsonNode root = objectMapper.readTree(response.body());
        JsonNode textNode = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");
        if (textNode.isMissingNode() || textNode.asText().isBlank()) {
            throw new RuntimeException("Gemini không trả về nội dung phân tích");
        }

        String rawJson = stripCodeFences(textNode.asText());
        JsonNode parsed = objectMapper.readTree(rawJson);

        List<PossibleConditionDTO> conditions = new ArrayList<>();
        if (parsed.has("possibleConditions") && parsed.get("possibleConditions").isArray()) {
            for (JsonNode c : parsed.get("possibleConditions")) {
                conditions.add(PossibleConditionDTO.builder()
                        .name(c.path("name").asText("Cần thăm khám nha khoa"))
                        .probability(c.path("probability").asText("Trung bình"))
                        .explanation(c.path("explanation").asText(""))
                        .build());
            }
        }

        List<String> keywords = readStringArray(parsed.get("specialtyKeywords"));
        List<String> serviceCodes = readStringArray(parsed.get("recommendedServiceCodes"));
        String overallAdvice = parsed.path("overallAdvice").asText("").trim();
        if (overallAdvice.isEmpty()) {
            overallAdvice = "Bạn nên giữ vệ sinh răng miệng nhẹ nhàng và đặt lịch để bác sĩ chuyên khoa kiểm tra trực tiếp nguyên nhân.";
        }
        List<String> possibleCauses = readStringArray(parsed.get("possibleCauses"));
        List<String> painReliefTips = readStringArray(parsed.get("painReliefTips"));
        List<String> advice = readStringArray(parsed.get("homeCareAdvice"));
        List<String> thingsToAvoid = readStringArray(parsed.get("thingsToAvoid"));
        List<String> beforeVisitTips = readStringArray(parsed.get("beforeVisitTips"));
        List<String> redFlags = readStringArray(parsed.get("redFlags"));

        String urgencyLevel = normalizeUrgency(parsed.path("urgencyLevel").asText("MEDIUM"));

        return RawTriageResult.builder()
                .urgencyLevel(urgencyLevel)
                .urgencyLabel(parsed.path("urgencyLabel").asText(defaultUrgencyLabel(urgencyLevel)))
                .urgencyExplanation(parsed.path("urgencyExplanation").asText("Nên đặt lịch khám để bác sĩ kiểm tra trực tiếp."))
                .possibleConditions(conditions)
                .recommendedSpecialty(parsed.path("recommendedSpecialty").asText("Nha khoa Tổng quát"))
                .specialtyKeywords(keywords)
                .recommendedServiceCodes(serviceCodes)
                .overallAdvice(overallAdvice)
                .possibleCauses(possibleCauses)
                .painReliefTips(painReliefTips)
                .homeCareAdvice(advice)
                .thingsToAvoid(thingsToAvoid)
                .beforeVisitTips(beforeVisitTips)
                .redFlags(redFlags)
                .bookingSummaryNote(parsed.path("bookingSummaryNote").asText(""))
                .aiSource("GEMINI")
                .build();
    }

    private String buildPrompt(AiDiagnosisRequest req, List<DentalService> services, List<User> doctors, String patientAllergies) {
        String servicesCatalog = services.stream()
                .map(s -> String.format("- code: %s | name: %s | category: %s", s.getCode(), s.getName(), s.getCategory()))
                .collect(Collectors.joining("\n"));

        String specialtiesList = doctors.stream()
                .map(User::getSpecialty)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.joining("\n- "));

        String symptoms = req.getSelectedSymptoms() != null && !req.getSelectedSymptoms().isEmpty()
                ? String.join(", ", req.getSelectedSymptoms())
                : "Không chọn chip triệu chứng";

        return """
                Bạn là trợ lý sàng lọc triệu chứng nha khoa sơ bộ (Dental Triage AI) của phòng khám ZenBooking tại Việt Nam.
                Lưu ý: Chỉ đưa ra phân tích sàng lọc sơ bộ, KHÔNG kết luận chẩn đoán y khoa khẳng định.

                THÔNG TIN BỆNH NHÂN CUNG CẤP:
                - Triệu chứng đã chọn: %s
                - Mô tả tự do: %s
                - Vị trí răng / vùng miệng: %s
                - Mức độ đau (1-10): %s
                - Thời gian xuất hiện: %s
                - Tiền sử dị ứng ghi nhận: %s
                - Có ảnh đính kèm: %s

                DANH MỤC DỊCH VỤ HIỆN CÓ CỦA PHÒNG KHÁM:
                %s

                CÁC CHUYÊN KHOA BÁC SĨ HIỆN CÓ:
                - %s

                HÃY TRẢ VỀ DUY NHẤT MỘT JSON OBJECT HỢP LỆ THEO SCHEMA SAU (tiếng Việt):
                {
                  "urgencyLevel": "LOW | MEDIUM | HIGH | EMERGENCY",
                  "urgencyLabel": "Nhãn ngắn tiếng Việt (VD: Khẩn cấp - Cần khám ngay trong ngày)",
                  "urgencyExplanation": "Giải thích ngắn 1-2 câu về mức độ ưu tiên",
                  "possibleConditions": [
                    {
                      "name": "Tên tình trạng răng miệng có thể gặp",
                      "probability": "Cao | Trung bình | Thấp",
                      "explanation": "Lý do ngắn gọn dựa trên triệu chứng/ảnh"
                    }
                  ],
                  "recommendedSpecialty": "Tên chuyên khoa phù hợp nhất từ danh sách chuyên khoa phòng khám",
                  "specialtyKeywords": ["2-4 từ khóa tiếng Việt ngắn để khớp chuyên khoa bác sĩ, VD: Răng khôn, Chỉnh nha, Implant, Thẩm mỹ, Nha chu, Tổng quát"],
                  "recommendedServiceCodes": ["1-2 mã code dịch vụ phù hợp nhất từ danh mục dịch vụ phòng khám"],
                  "overallAdvice": "Lời khuyên tổng quan thân thiện 2-3 câu, bám sát triệu chứng, mức độ đau và thời gian bị",
                  "possibleCauses": ["2-4 nguyên nhân dễ hiểu giải thích vì sao bệnh nhân bị tình trạng này"],
                  "painReliefTips": ["2-4 cách giảm đau / xoa dịu khó chịu tạm thời an toàn tại nhà (KHÔNG kê đơn kháng sinh hay liều thuốc cụ thể; nhắc không tự nhét thuốc lên nướu/lỗ sâu)"],
                  "homeCareAdvice": ["2-4 hướng dẫn vệ sinh & chăm sóc răng miệng hàng ngày phù hợp"],
                  "thingsToAvoid": ["2-4 thói quen, đồ ăn hoặc hành động cần tránh để không làm nặng thêm"],
                  "beforeVisitTips": ["2-3 việc bệnh nhân nên chuẩn bị trước khi đến phòng khám"],
                  "redFlags": ["2-3 dấu hiệu cảnh báo cần đi khám/cấp cứu nha khoa ngay"],
                  "bookingSummaryNote": "Tóm tắt ngắn gọn (<= 220 ký tự) để điền sẵn vào ô Ghi chú đặt lịch cho bác sĩ đọc"
                }
                """.formatted(
                symptoms,
                req.getSymptomsText() != null ? req.getSymptomsText() : "Không có",
                req.getToothArea() != null ? req.getToothArea() : "Chưa rõ",
                req.getPainLevel() != null ? req.getPainLevel() : "Chưa rõ",
                req.getDuration() != null ? req.getDuration() : "Chưa rõ",
                (patientAllergies != null && !patientAllergies.isBlank()) ? patientAllergies : "Chưa ghi nhận",
                (req.getImageBase64() != null && !req.getImageBase64().isBlank()) ? "Có (hãy quan sát ảnh răng/nướu đính kèm)" : "Không",
                servicesCatalog,
                specialtiesList
        );
    }

    private String extractPureBase64(String input) {
        int commaIdx = input.indexOf(',');
        if (input.startsWith("data:") && commaIdx > 0) {
            return input.substring(commaIdx + 1).trim();
        }
        return input.trim();
    }

    private String detectMimeType(String input) {
        if (input.startsWith("data:image/png")) return "image/png";
        if (input.startsWith("data:image/webp")) return "image/webp";
        return "image/jpeg";
    }

    private String stripCodeFences(String text) {
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }

    private List<String> readStringArray(JsonNode node) {
        List<String> list = new ArrayList<>();
        if (node != null && node.isArray()) {
            for (JsonNode item : node) {
                String v = item.asText("").trim();
                if (!v.isEmpty()) list.add(v);
            }
        }
        return list;
    }

    private String normalizeUrgency(String level) {
        if (level == null) return "MEDIUM";
        String upper = level.trim().toUpperCase(Locale.ROOT);
        return switch (upper) {
            case "LOW", "MEDIUM", "HIGH", "EMERGENCY" -> upper;
            default -> "MEDIUM";
        };
    }

    private String defaultUrgencyLabel(String level) {
        return switch (level) {
            case "EMERGENCY" -> "Khẩn cấp — Cần xử lý ngay trong ngày";
            case "HIGH" -> "Ưu tiên cao — Nên khám sớm trong 24–48 giờ";
            case "LOW" -> "Chủ động — Đặt lịch khám theo thời gian thuận tiện";
            default -> "Cần theo dõi — Nên đặt lịch khám trong tuần này";
        };
    }
}
