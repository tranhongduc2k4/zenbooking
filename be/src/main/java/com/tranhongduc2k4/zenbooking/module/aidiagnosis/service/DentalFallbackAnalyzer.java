package com.tranhongduc2k4.zenbooking.module.aidiagnosis.service;

import com.tranhongduc2k4.zenbooking.module.aidiagnosis.dto.AiDiagnosisRequest;
import com.tranhongduc2k4.zenbooking.module.aidiagnosis.dto.PossibleConditionDTO;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Component
public class DentalFallbackAnalyzer {

    private record ConditionGuidance(
            String overallAdvice,
            List<String> possibleCauses,
            List<String> painReliefTips,
            List<String> homeCareAdvice,
            List<String> thingsToAvoid,
            List<String> beforeVisitTips,
            List<String> redFlags
    ) {}

    public RawTriageResult analyze(AiDiagnosisRequest request) {
        StringBuilder raw = new StringBuilder();
        if (request.getSelectedSymptoms() != null) {
            raw.append(String.join(" ", request.getSelectedSymptoms())).append(" ");
        }
        if (request.getSymptomsText() != null) {
            raw.append(request.getSymptomsText()).append(" ");
        }
        if (request.getToothArea() != null) {
            raw.append(request.getToothArea());
        }

        String text = normalize(raw.toString());
        int pain = request.getPainLevel() != null ? request.getPainLevel() : 4;
        String duration = request.getDuration() != null ? request.getDuration() : "";

        boolean hasSwellingOrBleeding = containsAny(text, "sung nuou", "sung ma", "sung mat", "sung loi", "co mu", "chay mu", "ap xe", "chay mau nhieu", "chay mau khong cam", "sot", "chan thuong", "gay rang");
        boolean isWisdomTooth = containsAny(text, "rang khon", "moc lech", "moc ngam", "rang so 8", "ham trong cung");
        boolean isOrtho = containsAny(text, "nieng", "nieng rang", "khap khenh", "ho", "mom", "lech khop", "thua rang", "chinh nha");
        boolean isImplant = containsAny(text, "mat rang", "trong rang", "implant", "khuyet rang");
        boolean isWhitening = containsAny(text, "o vang", "xin mau", "tay trang", "lam trang");
        boolean isVeneer = containsAny(text, "me rang", "veneer", "dan su", "boc su", "phuc hinh");
        boolean isPerioOrPediatric = containsAny(text, "chay mau chan rang", "viem nuou", "viem loi", "cao rang", "hoi mieng", "tre em", "rang sua");

        String specialty;
        List<String> keywords;
        List<String> serviceCodes;
        List<PossibleConditionDTO> conditions = new ArrayList<>();
        ConditionGuidance guidance;

        if (isWisdomTooth) {
            specialty = "Chỉnh nha & Răng khôn";
            keywords = List.of("Răng khôn", "Chỉnh nha");
            serviceCodes = List.of("PIEZOTOME_EXTRACTION", "GENERAL_EXAM");
            conditions.add(PossibleConditionDTO.builder()
                    .name("Viêm lợi trùm / Răng khôn mọc lệch")
                    .probability("Cao")
                    .explanation("Triệu chứng đau vùng hàm trong cùng hoặc sưng nướu gợi ý răng khôn mọc kẹt gây chèn ép mô mềm.")
                    .build());
            conditions.add(PossibleConditionDTO.builder()
                    .name("Viêm nha chu vùng răng hàm lớn")
                    .probability("Trung bình")
                    .explanation("Thức ăn đọng ở kẽ răng số 7–8 có thể gây sưng đau quanh thân răng.")
                    .build());
            guidance = buildWisdomToothGuidance(pain);
        } else if (isOrtho) {
            specialty = "Chỉnh nha & Răng khôn";
            keywords = List.of("Chỉnh nha");
            serviceCodes = List.of("ORTHODONTICS_BRACES", "GENERAL_EXAM");
            conditions.add(PossibleConditionDTO.builder()
                    .name("Sai lệch khớp cắn / Răng mọc chen chúc")
                    .probability("Cao")
                    .explanation("Cần chụp phim X-quang và lấy dấu hàm để bác sĩ chỉnh nha lập phác đồ niềng răng phù hợp.")
                    .build());
            guidance = buildOrthoGuidance(pain);
        } else if (isImplant) {
            specialty = "Cấy ghép Implant";
            keywords = List.of("Implant", "Cấy ghép");
            serviceCodes = List.of("DENTAL_IMPLANT", "GENERAL_EXAM");
            conditions.add(PossibleConditionDTO.builder()
                    .name("Mất răng cần phục hồi trụ chân răng")
                    .probability("Cao")
                    .explanation("Mất răng lâu ngày dễ gây tiêu xương hàm và xô lệch răng kế cận, nên thăm khám sớm để đánh giá mật độ xương.")
                    .build());
            guidance = buildImplantGuidance(pain);
        } else if (isWhitening) {
            specialty = "Nha khoa Thẩm mỹ";
            keywords = List.of("Thẩm mỹ", "Tẩy trắng");
            serviceCodes = List.of("LASER_WHITENING", "SCALING_POLISHING");
            conditions.add(PossibleConditionDTO.builder()
                    .name("Nhiễm màu men răng ngoại sinh")
                    .probability("Cao")
                    .explanation("Răng ố vàng thường do sắc tố thực phẩm hoặc mảng bám vôi răng; nên lấy cao răng trước khi tẩy trắng Laser.")
                    .build());
            guidance = buildWhiteningGuidance();
        } else if (isVeneer) {
            specialty = "Phục hình Thẩm mỹ & Dán sứ Veneer";
            keywords = List.of("Veneer", "Phục hình", "Thẩm mỹ");
            serviceCodes = List.of("GENERAL_EXAM", "LASER_WHITENING");
            conditions.add(PossibleConditionDTO.builder()
                    .name("Mẻ rìa cắn / Khiếm khuyết hình thể răng")
                    .probability("Cao")
                    .explanation("Bác sĩ phục hình sẽ đánh giá mức độ tổn thương mô răng để tư vấn trám thẩm mỹ hoặc dán sứ Veneer.")
                    .build());
            guidance = buildVeneerGuidance(pain);
        } else if (isPerioOrPediatric) {
            specialty = "Nha chu & Răng trẻ em";
            keywords = List.of("Nha chu", "Răng trẻ em");
            serviceCodes = List.of("SCALING_POLISHING", "GENERAL_EXAM");
            conditions.add(PossibleConditionDTO.builder()
                    .name("Viêm nướu / Tích tụ cao răng dưới nướu")
                    .probability("Cao")
                    .explanation("Chảy máu chân răng khi đánh răng và hôi miệng là dấu hiệu điển hình của mảng bám vôi răng gây kích ứng nướu.")
                    .build());
            conditions.add(PossibleConditionDTO.builder()
                    .name("Viêm nha chu giai đoạn đầu")
                    .probability("Trung bình")
                    .explanation("Nếu kéo dài không xử lý có thể gây tụt lợi hoặc lung lay răng.")
                    .build());
            guidance = buildPerioGuidance(pain);
        } else {
            specialty = "Nha khoa Tổng quát & Trám răng";
            keywords = List.of("Tổng quát", "Trám răng");
            serviceCodes = List.of("GENERAL_EXAM", "SCALING_POLISHING");
            conditions.add(PossibleConditionDTO.builder()
                    .name("Sâu răng / Mòn men răng gây ê buốt")
                    .probability("Cao")
                    .explanation("Cơn đau nhức hoặc ê buốt khi ăn uống nóng lạnh thường liên quan đến lỗ sâu ngà răng hoặc hở cổ chân răng.")
                    .build());
            if (pain >= 6) {
                conditions.add(PossibleConditionDTO.builder()
                        .name("Nguy cơ viêm tủy răng")
                        .probability("Trung bình")
                        .explanation("Cơn đau cường độ cao hoặc đau về đêm cần được bác sĩ chụp phim kiểm tra buồng tủy.")
                        .build());
            }
            guidance = buildGeneralGuidance(pain);
        }

        String urgencyLevel;
        String urgencyLabel;
        String urgencyExplanation;
        if (pain >= 8 || hasSwellingOrBleeding) {
            urgencyLevel = "EMERGENCY";
            urgencyLabel = "Khẩn cấp — Cần khám ngay trong ngày";
            urgencyExplanation = "Triệu chứng đau dữ dội hoặc sưng/chảy máu cần được bác sĩ trực xử lý sớm để tránh biến chứng nhiễm trùng lan rộng.";
        } else if (pain >= 6 || (containsAny(normalize(duration), "tuan", "thang") && pain >= 4)) {
            urgencyLevel = "HIGH";
            urgencyLabel = "Ưu tiên cao — Nên khám trong 24–48 giờ";
            urgencyExplanation = "Mức độ khó chịu đáng kể và có nguy cơ tiến triển nặng hơn nếu trì hoãn.";
        } else if (pain >= 3) {
            urgencyLevel = "MEDIUM";
            urgencyLabel = "Cần theo dõi — Đặt lịch khám trong tuần này";
            urgencyExplanation = "Tình trạng hiện ở mức trung bình, phù hợp để đặt lịch thăm khám và chụp phim kiểm tra.";
        } else {
            urgencyLevel = "LOW";
            urgencyLabel = "Chủ động — Đặt lịch theo thời gian thuận tiện";
            urgencyExplanation = "Nhu cầu thẩm mỹ hoặc kiểm tra định kỳ, bạn có thể chọn lịch hẹn phù hợp.";
        }

        String summarySymptoms = (request.getSelectedSymptoms() != null && !request.getSelectedSymptoms().isEmpty())
                ? String.join(", ", request.getSelectedSymptoms())
                : "Khám sàng lọc triệu chứng";
        String summaryNote = String.format("[Sàng lọc AI] %s | Vùng: %s | Đau: %d/10 | Thời gian: %s | Chuyên khoa gợi ý: %s%s",
                summarySymptoms,
                request.getToothArea() != null && !request.getToothArea().isBlank() ? request.getToothArea() : "Chưa xác định",
                pain,
                !duration.isBlank() ? duration : "Mới xuất hiện",
                specialty,
                (request.getSymptomsText() != null && !request.getSymptomsText().isBlank())
                        ? " | Mô tả: " + truncate(request.getSymptomsText().trim(), 80)
                        : "");

        return RawTriageResult.builder()
                .urgencyLevel(urgencyLevel)
                .urgencyLabel(urgencyLabel)
                .urgencyExplanation(urgencyExplanation)
                .possibleConditions(conditions)
                .recommendedSpecialty(specialty)
                .specialtyKeywords(keywords)
                .recommendedServiceCodes(serviceCodes)
                .overallAdvice(guidance.overallAdvice())
                .possibleCauses(guidance.possibleCauses())
                .painReliefTips(guidance.painReliefTips())
                .homeCareAdvice(guidance.homeCareAdvice())
                .thingsToAvoid(guidance.thingsToAvoid())
                .beforeVisitTips(guidance.beforeVisitTips())
                .redFlags(guidance.redFlags())
                .bookingSummaryNote(truncate(summaryNote, 240))
                .aiSource("RULE_BASED_FALLBACK")
                .build();
    }

    private ConditionGuidance buildWisdomToothGuidance(int pain) {
        String overall = pain >= 7
                ? "Tình trạng đau vùng răng khôn mức " + pain + "/10 thường do lợi trùm đang viêm hoặc răng mọc lệch chèn ép. Bạn nên giữ sạch vùng hàm trong, giảm sưng tạm thời bằng chườm lạnh và đặt lịch khám/chụp X-quang sớm để bác sĩ xử lý dứt điểm."
                : "Răng khôn mọc kẹt hoặc viêm lợi trùm nhẹ có thể tái phát nhiều đợt nếu không kiểm tra hướng mọc. Bạn nên đặt lịch chụp phim X-quang để bác sĩ đánh giá có cần nhổ bằng công nghệ Piezotome hay vệ sinh túi lợi.";
        return new ConditionGuidance(
                overall,
                List.of(
                        "Cung hàm hẹp không đủ khoảng trống khiến răng số 8 mọc lệch, mọc ngầm hoặc đâm sang răng số 7 kế cận.",
                        "Mảnh vụn thức ăn và vi khuẩn dễ mắc kẹt dưới vạt lợi trùm gây sưng tấy, đau nhức và hôi miệng.",
                        "Chấn thương khớp cắn do răng khôn hàm đối diện cắn chạm vào vùng nướu đang sưng."
                ),
                List.of(
                        "Chườm lạnh ngoài vùng má bị sưng đau 10–15 phút mỗi lần (bọc đá qua khăn sạch), lặp lại cách 1–2 giờ để làm dịu cơn đau và giảm sưng.",
                        "Súc miệng nhẹ nhàng bằng nước muối sinh lý 0.9% ấm sau khi ăn để rửa trôi mảng bám ở kẽ răng trong cùng.",
                        "Kê cao gối hơn bình thường khi nằm ngủ để giảm áp lực mạch máu dồn về vùng hàm.",
                        "Nếu quá đau, hãy hỏi ý kiến dược sĩ/bác sĩ về thuốc giảm đau không kê đơn phù hợp; tuyệt đối không tự mua kháng sinh hay đặt thuốc trực tiếp lên nướu."
                ),
                List.of(
                        "Ăn các món mềm, nguội như cháo, súp, sữa chua và nhai sang bên hàm còn lại.",
                        "Dùng bàn chải đầu nhỏ lông mềm làm sạch nhẹ nhàng vùng răng hàm sau mỗi bữa ăn."
                ),
                List.of(
                        "Không dùng tăm hoặc vật nhọn chọc/khều vào phần lợi trùm đang sưng vì dễ gây rách và nhiễm trùng nặng hơn.",
                        "Tránh đồ ăn cứng, giòn, cay nóng, đồ uống có cồn và không hút thuốc lá.",
                        "Không chườm nóng trực tiếp lên má khi vùng hàm đang sưng viêm cấp."
                ),
                List.of(
                        "Ăn nhẹ no bụng trước khi đến khám (đặc biệt hữu ích nếu bác sĩ chỉ định tiểu phẫu nhổ răng khôn).",
                        "Ghi nhớ các thuốc đang sử dụng (nếu có) và tiền sử dị ứng thuốc tê/kháng sinh để báo bác sĩ.",
                        "Chuẩn bị tâm lý thoải mái để chụp phim X-quang kiểm tra chân răng."
                ),
                List.of(
                        "Sưng má lan rộng xuống vùng cổ hoặc dưới hàm, kèm sốt cao trên 38°C.",
                        "Khít hàm nặng (không há được miệng) hoặc cảm thấy đau khi nuốt, khó thở.",
                        "Có mủ chảy ra quanh răng khôn kèm mùi hôi nặng."
                )
        );
    }

    private ConditionGuidance buildOrthoGuidance(int pain) {
        String overall = pain >= 5
                ? "Tình trạng sai lệch khớp cắn kèm cảm giác ê mỏi mức " + pain + "/10 cần được bác sĩ chỉnh nha kiểm tra lực nhai và khớp thái dương hàm trước khi lập phác đồ niềng răng."
                : "Các vấn đề răng chen chúc, hô, móm hoặc thưa răng có thể cải thiện hiệu quả bằng niềng răng mắc cài hoặc khay trong suốt. Bạn nên đặt lịch thăm khám để được chụp phim và scan dấu răng 3D.";
        return new ConditionGuidance(
                overall,
                List.of(
                        "Yếu tố di truyền về kích thước xương hàm nhỏ nhưng kích thước răng lớn gây mọc chen chúc hoặc hô/móm.",
                        "Mất răng sữa quá sớm hoặc răng khôn mọc đẩy xô lệch cung hàm.",
                        "Thói quen xấu từ nhỏ như đẩy lưỡi, thở miệng, mút tay hoặc nghiến răng."
                ),
                List.of(
                        "Nếu đang đau mỏi khớp hàm hoặc khó chịu khi ăn nhai, hãy chuyển sang thức ăn mềm, cắt nhỏ miếng thức ăn.",
                        "Chườm ấm nhẹ vùng cơ nhai hai bên má 10 phút giúp thư giãn cơ hàm nếu có cảm giác căng mỏi.",
                        "Nếu đang đeo khí cụ/mắc cài bị cọ xát má môi, hãy dùng sáp nha khoa bọc lên vị trí gây cộm và súc nước muối ấm."
                ),
                List.of(
                        "Chải răng kỹ sau ăn và kết hợp chỉ nha khoa hoặc máy tăm nước để làm sạch các kẽ răng mọc chen chúc.",
                        "Khám tổng quát để xử lý sạch cao răng hoặc răng sâu (nếu có) trước khi gắn mắc cài."
                ),
                List.of(
                        "Tránh cắn xé đồ quá cứng như xương, sụn, đá lạnh hoặc mở nắp chai bằng răng.",
                        "Không tự ý mua hàm chỉnh nha trôi nổi trên mạng về đeo vì dễ làm lung lay chân răng và sai khớp cắn nặng hơn."
                ),
                List.of(
                        "Xác định trước mong muốn thẩm mỹ (thích mắc cài kim loại, mắc cài sứ hay khay trong suốt) để bác sĩ tư vấn chi tiết.",
                        "Mang theo phim X-quang hàm mặt cũ nếu bạn từng chụp trong vòng 6 tháng gần đây."
                ),
                List.of(
                        "Đau khớp thái dương hàm dữ dội, có tiếng lục cục kèm kẹt khớp không há/ngậm miệng được.",
                        "Răng lung lay bất thường hoặc tụt lợi nhanh ở vùng răng mọc lệch."
                )
        );
    }

    private ConditionGuidance buildImplantGuidance(int pain) {
        String overall = pain >= 5
                ? "Vùng mất răng đang có cảm giác đau nhức (" + pain + "/10) cần được bác sĩ kiểm tra xem có sót chân răng, viêm nướu hay tiêu xương hay không trước khi lên kế hoạch cấy ghép Implant."
                : "Mất răng nên được phục hồi sớm bằng trụ Implant để ngăn tiêu xương hàm và giữ ổn định khớp cắn cho các răng kế cận. Bác sĩ sẽ kiểm tra mật độ xương hàm qua phim CT để tư vấn phương án phù hợp.";
        return new ConditionGuidance(
                overall,
                List.of(
                        "Mất răng trước đó do sâu răng vỡ lớn không thể bảo tồn, viêm nha chu tiêu xương hoặc tai nạn chấn thương.",
                        "Khoảng trống mất răng để lâu ngày khiến xương hàm tiêu dần và các răng bên cạnh nghiêng đổ vào khoảng trống."
                ),
                List.of(
                        "Nếu vùng mất răng còn ê hoặc sưng nướu nhẹ, tránh nhai trực tiếp lên khoảng trống mất răng.",
                        "Súc miệng bằng nước muối sinh lý ấm sau khi ăn để giữ sạch vùng nướu trống và hạn chế tích tụ thức ăn.",
                        "Nếu có sưng nhẹ ngoài nướu, có thể chườm mát bên ngoài má 10 phút; không tự ý dùng thuốc giảm đau kéo dài nhiều ngày."
                ),
                List.of(
                        "Giữ vệ sinh kỹ hai răng kế cận khoảng trống mất răng để tránh sâu kẽ và viêm lợi.",
                        "Ưu tiên thực phẩm mềm, dễ nhai và bổ sung đầy đủ canxi, vitamin D."
                ),
                List.of(
                        "Tránh nhai đồ cứng, sắc nhọn (vỏ hạt, xương, đồ chiên giòn) đè trực tiếp lên phần nướu vùng mất răng.",
                        "Hạn chế hút thuốc lá vì nicotine làm giảm lưu thông máu nuôi xương và giảm tỷ lệ tích hợp trụ Implant."
                ),
                List.of(
                        "Tổng hợp trước tiền sử bệnh nền (tiểu đường, huyết áp, tim mạch, loãng xương) và danh sách thuốc đang uống (đặc biệt thuốc chống đông).",
                        "Nếu đang dùng hàm giả tháo lắp cũ gây cấn đau, hãy mang theo khi đi khám để bác sĩ kiểm tra."
                ),
                List.of(
                        "Sưng đau vùng nướu mất răng kèm chảy mủ hoặc sót chân răng gây sốt.",
                        "Tê bì môi dưới hoặc vùng cằm bất thường."
                )
        );
    }

    private ConditionGuidance buildWhiteningGuidance() {
        return new ConditionGuidance(
                "Răng ố vàng hoặc xỉn màu hoàn toàn có thể cải thiện an toàn với công nghệ Laser Whitening sau khi làm sạch mảng bám vôi răng. Bạn nên khám kiểm tra men răng trước để đảm bảo tẩy trắng đều màu và không bị ê buốt.",
                List.of(
                        "Sắc tố từ trà, cà phê, rượu vang, nước ngọt có màu, cà ri hoặc thuốc lá bám lâu ngày trên bề mặt men răng.",
                        "Tích tụ vôi răng (cao răng) ở cổ răng khiến tổng thể hàm răng trông tối màu hơn.",
                        "Lớp men răng mỏng dần theo tuổi tác làm lộ lớp ngà răng màu vàng nhạt bên dưới."
                ),
                List.of(
                        "Để phòng ngừa ê buốt trước và sau khi tẩy trắng: hãy dùng kem đánh răng dành cho răng nhạy cảm (chứa Potassium Nitrate hoặc Fluoride) trước buổi hẹn 3–5 ngày.",
                        "Uống nước ở nhiệt độ phòng, tránh đồ uống quá lạnh nếu răng thuộc cơ địa nhạy cảm.",
                        "Nếu cảm thấy ê nhẹ sau khi làm trắng, súc miệng bằng nước ấm nhẹ và nghỉ ngơi, cảm giác thường hết sau 24–48 giờ."
                ),
                List.of(
                        "Đánh răng đúng cách 2 lần/ngày, dùng chỉ nha khoa và súc miệng ngay sau khi uống cà phê hoặc trà.",
                        "Nên thực hiện lấy cao răng định kỳ 6 tháng/lần trước khi tẩy trắng."
                ),
                List.of(
                        "Tuyệt đối tránh dùng chanh, muối hạt, than hoạt tính hoặc miếng dán/bột tẩy trắng trôi nổi vì dễ làm mòn men răng và gây ê buốt kéo dài.",
                        "Tránh thực phẩm/đồ uống sậm màu (cà phê, trà đậm, bún bò, nước tương, rượu vang đỏ) và thuốc lá trong 48 giờ sau tẩy trắng."
                ),
                List.of(
                        "Đánh răng sạch trước khi đến phòng khám; nếu có lỗ sâu răng hoặc tụt lợi hở cổ răng, cần trám bảo vệ trước khi tẩy trắng.",
                        "Trao đổi trước với bác sĩ nếu bạn có răng sứ hoặc miếng trám ở răng cửa vì thuốc tẩy trắng chỉ tác động lên răng thật."
                ),
                List.of(
                        "Răng đổi màu đen/xám đột ngột ở một răng đơn lẻ kèm đau nhức (có thể do chết tủy, cần điều trị tủy chứ không chỉ tẩy trắng bề mặt).",
                        "Ê buốt dữ dội kéo dài nhiều ngày kèm sưng chảy máu nướu."
                )
        );
    }

    private ConditionGuidance buildVeneerGuidance(int pain) {
        String overall = pain >= 5
                ? "Răng sứt mẻ kèm đau hoặc ê buốt (" + pain + "/10) có thể đã ảnh hưởng gần đến lớp ngà sâu hoặc tủy răng. Bạn nên khám sớm để bác sĩ bảo vệ mô răng kịp thời trước khi cân nhắc trám thẩm mỹ hay dán sứ Veneer."
                : "Các khiếm khuyết như mẻ rìa cắn, răng thưa nhẹ hoặc hình thể răng chưa đều có thể được phục hình tự nhiên bằng trám thẩm mỹ hoặc dán sứ Veneer ít xâm lấn.";
        return new ConditionGuidance(
                overall,
                List.of(
                        "Thói quen cắn đồ cứng (đá viên, hạt dưa, xương, càng cua) hoặc dùng răng cắn vật cứng.",
                        "Chấn thương va đập vùng miệng hoặc thói quen nghiến răng khi ngủ làm mòn/mẻ rìa cắn.",
                        "Men răng yếu do sâu răng tiềm ẩn hoặc mòn cổ chân răng lâu ngày."
                ),
                List.of(
                        "Nếu cạnh răng bị mẻ sắc nhọn gây cọ xát rách môi/lưỡi, bạn có thể tạm bọc bằng một ít sáp nha khoa cho đến khi gặp bác sĩ.",
                        "Nếu răng mẻ bị ê buốt khi hít gió hoặc uống nước, hãy tránh đồ quá nóng/lạnh/chua và dùng kem đánh răng chống ê buốt.",
                        "Súc miệng bằng nước muối sinh lý nhẹ nếu có trầy xước nhẹ mô mềm quanh môi nướu."
                ),
                List.of(
                        "Ăn thức ăn mềm, nhai ở vùng răng hàm lành lặn để tránh mẻ vỡ lan rộng thêm.",
                        "Giữ vệ sinh vùng răng tổn thương bằng bàn chải lông mềm."
                ),
                List.of(
                        "Không dùng răng cửa để cắn xé thức ăn cứng hoặc dai (mía, ổi xanh, bánh mì vỏ cứng).",
                        "Tránh tự mài giũa cạnh răng mẻ tại nhà bằng bất kỳ dụng cụ nào."
                ),
                List.of(
                        "Nếu răng vừa bị gãy/mẻ do tai nạn, hãy nhặt mảnh răng vỡ (cầm nhẹ phần thân, không chà rửa mạnh) ngâm vào nước muối sinh lý hoặc sữa tươi không đường mang theo.",
                        "Chuẩn bị hình ảnh nụ cười hoặc tông màu răng tự nhiên bạn mong muốn để trao đổi cùng bác sĩ phục hình."
                ),
                List.of(
                        "Thấy chấm đỏ hoặc chảy máu từ giữa lõi răng bị gãy (nguy cơ lộ tủy, cần xử lý cấp cứu ngay).",
                        "Răng bị lung lay mạnh, lệch vị trí hoặc đau dữ dội không dứt."
                )
        );
    }

    private ConditionGuidance buildPerioGuidance(int pain) {
        String overall = pain >= 5
                ? "Tình trạng viêm nướu/nha chu gây đau nhức mức " + pain + "/10 cho thấy mô nướu đang bị kích ứng mạnh hoặc có túi nha chu. Bạn nên lấy cao răng và điều trị viêm sớm để tránh tụt lợi và tiêu xương."
                : "Chảy máu chân răng, sưng nướu hoặc hơi thở có mùi thường bắt nguồn từ cao răng tích tụ dưới nướu. Cạo vôi răng siêu âm kết hợp vệ sinh đúng cách sẽ giúp nướu hồng hào trở lại nhanh chóng.";
        return new ConditionGuidance(
                overall,
                List.of(
                        "Mảng bám thức ăn và cao răng tích tụ lâu ngày dọc viền nướu, tạo điều kiện cho vi khuẩn gây viêm nướu và tụt lợi.",
                        "Đánh răng quá mạnh theo chiều ngang hoặc dùng bàn chải lông cứng làm tổn thương mô nướu.",
                        "Không làm sạch kẽ răng bằng chỉ nha khoa; ở trẻ em có thể do sâu răng sữa hoặc viêm lợi mọc răng."
                ),
                List.of(
                        "Súc miệng nhẹ nhàng bằng nước muối sinh lý ấm 2–3 lần/ngày để làm dịu nướu sưng đỏ và giảm mùi hôi miệng.",
                        "Chuyển sang bàn chải lông siêu mềm, chải nhẹ nhàng nghiêng góc 45° hướng về phía viền nướu.",
                        "Nếu nướu sưng nhức tại chỗ, có thể chườm mát ngoài má 10 phút giúp giảm cảm giác căng tức."
                ),
                List.of(
                        "Dùng chỉ nha khoa hoặc bàn chải kẽ làm sạch nhẹ nhàng giữa các răng mỗi tối trước khi ngủ.",
                        "Uống đủ nước và ăn nhiều rau xanh, trái cây giàu vitamin C để hỗ trợ mô nướu mau lành."
                ),
                List.of(
                        "Không ngừng đánh răng chỉ vì thấy rướm máu nhẹ — việc bỏ chải sẽ khiến mảng bám dày thêm và viêm nặng hơn.",
                        "Tránh dùng tăm tre nhọn xỉa răng vì dễ đâm tổn thương gai nướu và gây thưa kẽ răng.",
                        "Hạn chế đồ ngọt dính, nước có ga và thuốc lá."
                ),
                List.of(
                        "Ghi nhận xem tình trạng chảy máu chỉ xảy ra khi đánh răng hay tự chảy tự phát, và có răng nào lung lay hay không.",
                        "Nếu là bệnh nhi, cha mẹ nên cho bé ăn nhẹ trước buổi khám để bé hợp tác thoải mái với bác sĩ."
                ),
                List.of(
                        "Chảy máu chân răng tự phát nhiều, khó cầm hoặc kèm bầm tím bất thường trên da.",
                        "Nướu sưng phồng có ổ mủ, răng lung lay nhiều hoặc trẻ sốt cao bỏ ăn."
                )
        );
    }

    private ConditionGuidance buildGeneralGuidance(int pain) {
        String overall = pain >= 6
                ? "Cơn đau răng mức " + pain + "/10 có thể liên quan đến sâu răng sâu hoặc kích thích tủy răng. Bạn nên đặt lịch khám sớm trong 24–48 giờ để bác sĩ chụp phim và xử lý giữ răng kịp thời."
                : "Tình trạng đau âm ỉ hoặc ê buốt răng thường xuất phát từ lỗ sâu ngà răng hoặc mòn cổ chân răng. Việc thăm khám và trám bít sớm rất nhẹ nhàng và giúp ngăn ngừa viêm tủy về sau.";
        return new ConditionGuidance(
                overall,
                List.of(
                        "Vi khuẩn trong mảng bám lên men đường/tinh bột tạo axit ăn mòn men răng và hình thành lỗ sâu ngà răng.",
                        "Mòn cổ chân răng do chải răng quá mạnh theo chiều ngang hoặc hay ăn uống đồ chua (chanh, nước có ga).",
                        "Nứt răng li ti hoặc miếng trám cũ bị hở khiến kích thích truyền trực tiếp vào buồng tủy khi ăn nóng/lạnh."
                ),
                List.of(
                        "Súc miệng bằng nước muối sinh lý ấm sau khi ăn để làm sạch thức ăn mắc trong lỗ sâu, giảm kích ứng gây nhức.",
                        "Nếu đau nhói hoặc ê buốt vùng má, chườm lạnh bên ngoài má 10–15 phút (qua khăn sạch) để làm dịu dẫn truyền đau.",
                        "Kê gối cao khi ngủ vào ban đêm để hạn chế máu dồn về vùng răng đang viêm gây đau giật.",
                        "Dùng kem đánh răng chống ê buốt và hỏi dược sĩ/bác sĩ nếu cần thuốc giảm đau thông thường — tuyệt đối không tự mua kháng sinh hay nhét tỏi, lá cây, thuốc vào lỗ sâu."
                ),
                List.of(
                        "Giữ vệ sinh vùng răng đau nhẹ nhàng bằng bàn chải lông mềm và nước ấm (tránh nước quá lạnh).",
                        "Nhai sang bên hàm khỏe mạnh cho đến khi được bác sĩ thăm khám."
                ),
                List.of(
                        "Tránh đồ ăn/thức uống quá nóng, quá lạnh, quá ngọt hoặc chua vì dễ kích hoạt cơn đau buốt dữ dội.",
                        "Tuyệt đối không tự ý nhét thuốc giảm đau, tỏi, dầu gió hay rượu thuốc trực tiếp vào lỗ sâu vì có thể gây bỏng niêm mạc nướu nghiêm trọng.",
                        "Không nhai thức ăn cứng trên chiếc răng đang đau để tránh nứt vỡ thành răng."
                ),
                List.of(
                        "Ghi nhớ giúp bác sĩ 3 thông tin: cơn đau xuất hiện khi ăn nóng/lạnh hay tự đau, có đau tăng vào ban đêm không, và kéo dài bao lâu sau khi ngừng kích thích.",
                        "Đánh răng sạch nhẹ nhàng trước khi đến phòng khám."
                ),
                List.of(
                        "Đau nhức dữ dội liên tục về đêm không ngủ được hoặc không đáp ứng giảm đau thông thường.",
                        "Sưng má, sưng lợi có nốt mủ hoặc kèm sốt cao, mệt mỏi."
                )
        );
    }

    private String normalize(String input) {
        if (input == null) return "";
        String n = Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'D');
        return n.toLowerCase(Locale.ROOT);
    }

    private boolean containsAny(String haystack, String... needles) {
        for (String needle : needles) {
            Pattern p = Pattern.compile("\\b" + Pattern.quote(needle) + "\\b");
            if (p.matcher(haystack).find()) return true;
        }
        return false;
    }

    private String truncate(String s, int maxLen) {
        if (s == null || s.length() <= maxLen) return s;
        return s.substring(0, maxLen - 3) + "...";
    }
}
