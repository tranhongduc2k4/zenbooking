package com.tranhongduc2k4.zenbooking.module.schedule.config;

import com.tranhongduc2k4.zenbooking.module.schedule.entity.*;
import com.tranhongduc2k4.zenbooking.module.schedule.repository.DoctorScheduleOverrideRepository;
import com.tranhongduc2k4.zenbooking.module.schedule.repository.DoctorWeeklyScheduleRepository;
import com.tranhongduc2k4.zenbooking.module.user.entity.Role;
import com.tranhongduc2k4.zenbooking.module.user.entity.User;
import com.tranhongduc2k4.zenbooking.module.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Component
@Order(2)
@RequiredArgsConstructor
@Slf4j
public class ScheduleDataInitializer implements CommandLineRunner {

    private final DoctorWeeklyScheduleRepository weeklyRepository;
    private final DoctorScheduleOverrideRepository overrideRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public void run(String... args) {
        List<User> doctors = userRepository.findByRoleOrderByIdAsc(Role.DOCTOR);
        if (doctors.isEmpty()) {
            log.info("Chưa có bác sĩ trong hệ thống, bỏ qua khởi tạo ca làm mẫu.");
            return;
        }

        if (weeklyRepository.count() == 0) {
            log.info("Đang khởi tạo lịch ca làm & lịch trực mẫu cho {} bác sĩ...", doctors.size());
            List<DoctorWeeklySchedule> seeds = new ArrayList<>();
            DayOfWeek[] allDays = DayOfWeek.values();

            for (int idx = 0; idx < doctors.size(); idx++) {
                User doc = doctors.get(idx);
                // Mỗi bác sĩ làm 5-6 ngày/tuần, nghỉ 1 ngày cố định xoay vòng (CN hoặc T7 hoặc T4)
                DayOfWeek restDay = switch (idx % 3) {
                    case 0 -> DayOfWeek.SUNDAY;
                    case 1 -> DayOfWeek.SATURDAY;
                    default -> DayOfWeek.WEDNESDAY;
                };

                for (int d = 0; d < allDays.length; d++) {
                    DayOfWeek day = allDays[d];
                    if (day == restDay) {
                        continue;
                    }

                    // Ca Sáng & Ca Chiều chuẩn cho đa số các ngày
                    boolean hasMorning = (idx + d) % 5 != 0;
                    boolean hasAfternoon = (idx + d) % 4 != 0;
                    if (!hasMorning && !hasAfternoon) {
                        hasMorning = true;
                    }

                    if (hasMorning) {
                        boolean weekendOnCall = (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) && idx % 2 == 0;
                        seeds.add(DoctorWeeklySchedule.builder()
                                .doctor(doc)
                                .dayOfWeek(day)
                                .shiftType(ShiftType.MORNING)
                                .onCall(weekendOnCall)
                                .active(true)
                                .note(weekendOnCall ? "Trực cuối tuần buổi sáng" : "Ca khám sáng cố định")
                                .build());
                    }

                    if (hasAfternoon) {
                        boolean weekendOnCall = (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) && idx % 2 == 1;
                        seeds.add(DoctorWeeklySchedule.builder()
                                .doctor(doc)
                                .dayOfWeek(day)
                                .shiftType(ShiftType.AFTERNOON)
                                .onCall(weekendOnCall)
                                .active(true)
                                .note(weekendOnCall ? "Trực cuối tuần buổi chiều" : "Ca khám chiều cố định")
                                .build());
                    }

                    // Phân công ca Tối / Trực cấp cứu xoay vòng mỗi ngày có ít nhất 1-2 bác sĩ trực
                    if ((d + idx) % doctors.size() == 0 || (doctors.size() > 2 && (d + idx + 1) % doctors.size() == 0)) {
                        seeds.add(DoctorWeeklySchedule.builder()
                                .doctor(doc)
                                .dayOfWeek(day)
                                .shiftType(ShiftType.EVENING)
                                .onCall(true)
                                .active(true)
                                .note("Trực cấp cứu & khám ngoài giờ")
                                .build());
                    }
                }
            }

            weeklyRepository.saveAll(seeds);
            log.info("Đã khởi tạo {} ca làm cố định cho đội ngũ bác sĩ.", seeds.size());
        }

        if (overrideRepository.count() == 0) {
            User firstDoctor = doctors.get(0);
            User secondDoctor = doctors.size() > 1 ? doctors.get(1) : firstDoctor;
            User admin = userRepository.findByRoleOrderByIdAsc(Role.ADMIN).stream().findFirst().orElse(null);

            DoctorScheduleOverride onCallToday = DoctorScheduleOverride.builder()
                    .doctor(firstDoctor)
                    .workDate(LocalDate.now())
                    .shiftType(ShiftType.EVENING)
                    .overrideType(OverrideType.ON_CALL_DUTY)
                    .status(OverrideStatus.APPROVED)
                    .reason("Trực cấp cứu nha khoa buổi tối hôm nay")
                    .adminNote("Đã phân công trực chính")
                    .requestedBy(admin != null ? admin : firstDoctor)
                    .reviewedBy(admin)
                    .build();

            DoctorScheduleOverride pendingLeave = DoctorScheduleOverride.builder()
                    .doctor(secondDoctor)
                    .workDate(LocalDate.now().plusDays(5))
                    .shiftType(ShiftType.MORNING)
                    .overrideType(OverrideType.DAY_OFF)
                    .status(OverrideStatus.PENDING)
                    .reason("Tham dự hội thảo chuyên đề nha khoa thẩm mỹ")
                    .requestedBy(secondDoctor)
                    .build();

            overrideRepository.saveAll(List.of(onCallToday, pendingLeave));
            log.info("Đã khởi tạo 2 bản ghi lịch trực / xin nghỉ mẫu.");
        }
    }
}
