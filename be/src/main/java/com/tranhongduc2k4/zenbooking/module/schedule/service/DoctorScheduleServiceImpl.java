package com.tranhongduc2k4.zenbooking.module.schedule.service;

import com.tranhongduc2k4.zenbooking.common.exception.CustomException;
import com.tranhongduc2k4.zenbooking.module.appointment.entity.Appointment;
import com.tranhongduc2k4.zenbooking.module.appointment.entity.AppointmentStatus;
import com.tranhongduc2k4.zenbooking.module.appointment.repository.AppointmentRepository;
import com.tranhongduc2k4.zenbooking.module.notification.entity.Notification;
import com.tranhongduc2k4.zenbooking.module.notification.entity.NotificationType;
import com.tranhongduc2k4.zenbooking.module.notification.service.NotificationService;
import com.tranhongduc2k4.zenbooking.module.schedule.dto.*;
import com.tranhongduc2k4.zenbooking.module.schedule.entity.*;
import com.tranhongduc2k4.zenbooking.module.schedule.repository.DoctorScheduleOverrideRepository;
import com.tranhongduc2k4.zenbooking.module.schedule.repository.DoctorWeeklyScheduleRepository;
import com.tranhongduc2k4.zenbooking.module.user.entity.Role;
import com.tranhongduc2k4.zenbooking.module.user.entity.User;
import com.tranhongduc2k4.zenbooking.module.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class DoctorScheduleServiceImpl implements DoctorScheduleService {

    private static final List<AppointmentStatus> ACTIVE_APPOINTMENT_STATUSES =
            List.of(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED);
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private final DoctorWeeklyScheduleRepository weeklyRepository;
    private final DoctorScheduleOverrideRepository overrideRepository;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;
    private final NotificationService notificationService;

    @Override
    @Transactional(readOnly = true)
    public List<EffectiveShiftDTO> getEffectiveShifts(Long doctorId, LocalDate date) {
        if (doctorId == null || date == null) {
            return Collections.emptyList();
        }
        List<DoctorWeeklySchedule> weekly = weeklyRepository.findByDoctorIdAndDayOfWeekAndActiveTrue(doctorId, date.getDayOfWeek());
        List<DoctorScheduleOverride> overrides = overrideRepository.findByDoctorIdAndWorkDateAndStatus(doctorId, date, OverrideStatus.APPROVED);
        return mergeEffectiveShifts(weekly, overrides);
    }

    private List<EffectiveShiftDTO> mergeEffectiveShifts(
            List<DoctorWeeklySchedule> weeklyForDay,
            List<DoctorScheduleOverride> approvedOverridesForDay
    ) {
        Map<ShiftType, EffectiveShiftDTO> shiftMap = new EnumMap<>(ShiftType.class);

        if (weeklyForDay != null) {
            for (DoctorWeeklySchedule ws : weeklyForDay) {
                if (Boolean.TRUE.equals(ws.getActive())) {
                    ShiftType st = ws.getShiftType();
                    shiftMap.put(st, toEffectiveShift(st, Boolean.TRUE.equals(ws.getOnCall()), "WEEKLY"));
                }
            }
        }

        if (approvedOverridesForDay != null) {
            for (DoctorScheduleOverride ov : approvedOverridesForDay) {
                if (ov.getOverrideType() == OverrideType.DAY_OFF) {
                    if (ov.getShiftType() == null) {
                        shiftMap.clear();
                    } else {
                        shiftMap.remove(ov.getShiftType());
                    }
                } else if (ov.getOverrideType() == OverrideType.EXTRA_SHIFT || ov.getOverrideType() == OverrideType.ON_CALL_DUTY) {
                    ShiftType st = ov.getShiftType();
                    if (st != null) {
                        boolean isOnCall = ov.getOverrideType() == OverrideType.ON_CALL_DUTY
                                || (shiftMap.containsKey(st) && shiftMap.get(st).isOnCall());
                        shiftMap.put(st, toEffectiveShift(st, isOnCall, ov.getOverrideType().name()));
                    }
                }
            }
        }

        return shiftMap.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(Map.Entry::getValue)
                .collect(Collectors.toList());
    }

    private EffectiveShiftDTO toEffectiveShift(ShiftType st, boolean onCall, String source) {
        return EffectiveShiftDTO.builder()
                .shiftType(st)
                .displayName(st.getDisplayName())
                .startTime(st.getStartTime())
                .endTime(st.getEndTime())
                .onCall(onCall)
                .source(source)
                .slots(st.getTimeSlots())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isDoctorWorkingAt(Long doctorId, LocalDate date, String hhmm) {
        if (doctorId == null || date == null || hhmm == null) {
            return false;
        }
        return getEffectiveShifts(doctorId, date).stream()
                .anyMatch(s -> s.getShiftType().containsTime(hhmm));
    }

    @Override
    @Transactional(readOnly = true)
    public long countDoctorsWorkingAt(LocalDate date, String hhmm) {
        if (date == null || hhmm == null) {
            return 0;
        }
        List<DoctorDateScheduleDTO> docs = getDoctorsOnDate(date);
        return docs.stream()
                .filter(d -> d.getShifts().stream().anyMatch(s -> s.getShiftType().containsTime(hhmm)))
                .count();
    }

    @Override
    @Transactional(readOnly = true)
    public BookingAvailabilityResponse getBookingAvailability(Long doctorId, LocalDate date) {
        if (date == null) {
            return BookingAvailabilityResponse.builder()
                    .doctorId(doctorId)
                    .shifts(Collections.emptyList())
                    .workingSlots(Collections.emptyList())
                    .bookedSlots(Collections.emptyList())
                    .hasShift(false)
                    .onCall(false)
                    .dayOff(false)
                    .build();
        }

        if (doctorId != null) {
            List<DoctorScheduleOverride> approved = overrideRepository
                    .findByDoctorIdAndWorkDateAndStatus(doctorId, date, OverrideStatus.APPROVED);
            List<EffectiveShiftDTO> shifts = getEffectiveShifts(doctorId, date);
            List<String> workingSlots = extractSlots(shifts);
            List<String> bookedSlots = appointmentRepository.findBookedTimesByDoctor(doctorId, date);

            Optional<DoctorScheduleOverride> fullDayOff = approved.stream()
                    .filter(ov -> ov.getOverrideType() == OverrideType.DAY_OFF && ov.getShiftType() == null)
                    .findFirst();

            return BookingAvailabilityResponse.builder()
                    .doctorId(doctorId)
                    .date(date)
                    .shifts(shifts)
                    .workingSlots(workingSlots)
                    .bookedSlots(bookedSlots)
                    .hasShift(!shifts.isEmpty())
                    .onCall(shifts.stream().anyMatch(EffectiveShiftDTO::isOnCall))
                    .dayOff(fullDayOff.isPresent() && shifts.isEmpty())
                    .dayOffReason(fullDayOff.map(DoctorScheduleOverride::getReason).orElse(null))
                    .build();
        }

        // Trường hợp "Bác sĩ bất kỳ": tổng hợp toàn bộ bác sĩ có ca trong ngày
        List<DoctorDateScheduleDTO> docs = getDoctorsOnDate(date);
        Map<ShiftType, EffectiveShiftDTO> combinedShifts = new EnumMap<>(ShiftType.class);
        for (DoctorDateScheduleDTO doc : docs) {
            for (EffectiveShiftDTO s : doc.getShifts()) {
                combinedShifts.merge(s.getShiftType(), s, (existing, incoming) -> EffectiveShiftDTO.builder()
                        .shiftType(existing.getShiftType())
                        .displayName(existing.getDisplayName())
                        .startTime(existing.getStartTime())
                        .endTime(existing.getEndTime())
                        .onCall(existing.isOnCall() || incoming.isOnCall())
                        .source("CLINIC")
                        .slots(existing.getSlots())
                        .build());
            }
        }

        List<EffectiveShiftDTO> shiftList = combinedShifts.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(Map.Entry::getValue)
                .collect(Collectors.toList());
        List<String> workingSlots = extractSlots(shiftList);

        List<Object[]> timeCounts = appointmentRepository.countBookedAppointmentsByTimeOnDate(date);
        Map<String, Long> bookedCountMap = new HashMap<>();
        for (Object[] row : timeCounts) {
            bookedCountMap.put((String) row[0], ((Number) row[1]).longValue());
        }

        List<String> fullyBooked = new ArrayList<>();
        for (String slot : workingSlots) {
            long workingCount = docs.stream()
                    .filter(d -> d.getShifts().stream().anyMatch(s -> s.getShiftType().containsTime(slot)))
                    .count();
            long bookedCount = bookedCountMap.getOrDefault(slot, 0L);
            if (workingCount == 0 || bookedCount >= workingCount) {
                fullyBooked.add(slot);
            }
        }

        return BookingAvailabilityResponse.builder()
                .doctorId(null)
                .date(date)
                .shifts(shiftList)
                .workingSlots(workingSlots)
                .bookedSlots(fullyBooked)
                .hasShift(!shiftList.isEmpty())
                .onCall(shiftList.stream().anyMatch(EffectiveShiftDTO::isOnCall))
                .dayOff(false)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DoctorDateScheduleDTO> getDoctorsOnDate(LocalDate date) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        return getRoster(targetDate, targetDate, null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DoctorDateScheduleDTO> getRoster(LocalDate startDate, LocalDate endDate, Long doctorId) {
        LocalDate start = startDate != null ? startDate : LocalDate.now();
        LocalDate end = endDate != null ? endDate : start;
        if (end.isBefore(start)) {
            throw new CustomException(HttpStatus.BAD_REQUEST, "Ngày kết thúc phải lớn hơn hoặc bằng ngày bắt đầu!");
        }

        List<User> doctors;
        if (doctorId != null) {
            User doc = userRepository.findById(doctorId)
                    .filter(u -> u.getRole() == Role.DOCTOR)
                    .orElseThrow(() -> new CustomException(HttpStatus.NOT_FOUND, "Không tìm thấy bác sĩ!"));
            doctors = List.of(doc);
        } else {
            doctors = userRepository.findByRoleOrderByIdAsc(Role.DOCTOR);
        }

        Map<Long, Map<DayOfWeek, List<DoctorWeeklySchedule>>> weeklyByDoctorAndDay = weeklyRepository.findByActiveTrue()
                .stream()
                .collect(Collectors.groupingBy(
                        ws -> ws.getDoctor().getId(),
                        Collectors.groupingBy(DoctorWeeklySchedule::getDayOfWeek)
                ));

        Map<Long, Map<LocalDate, List<DoctorScheduleOverride>>> overridesByDoctorAndDate = overrideRepository
                .findByWorkDateBetweenAndStatus(start, end, OverrideStatus.APPROVED)
                .stream()
                .collect(Collectors.groupingBy(
                        ov -> ov.getDoctor().getId(),
                        Collectors.groupingBy(DoctorScheduleOverride::getWorkDate)
                ));

        List<DoctorDateScheduleDTO> result = new ArrayList<>();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            for (User doc : doctors) {
                List<DoctorWeeklySchedule> weeklyForDay = weeklyByDoctorAndDay
                        .getOrDefault(doc.getId(), Collections.emptyMap())
                        .getOrDefault(d.getDayOfWeek(), Collections.emptyList());
                List<DoctorScheduleOverride> overridesForDay = overridesByDoctorAndDate
                        .getOrDefault(doc.getId(), Collections.emptyMap())
                        .getOrDefault(d, Collections.emptyList());

                List<EffectiveShiftDTO> shifts = mergeEffectiveShifts(weeklyForDay, overridesForDay);
                Optional<DoctorScheduleOverride> fullDayOff = overridesForDay.stream()
                        .filter(ov -> ov.getOverrideType() == OverrideType.DAY_OFF && ov.getShiftType() == null)
                        .findFirst();

                result.add(DoctorDateScheduleDTO.builder()
                        .doctorId(doc.getId())
                        .doctorName(doc.getFullName())
                        .specialty(doc.getSpecialty())
                        .date(d)
                        .shifts(shifts)
                        .workingSlots(extractSlots(shifts))
                        .onCall(shifts.stream().anyMatch(EffectiveShiftDTO::isOnCall))
                        .dayOff(fullDayOff.isPresent() && shifts.isEmpty())
                        .dayOffReason(fullDayOff.map(DoctorScheduleOverride::getReason).orElse(null))
                        .build());
            }
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DoctorWeeklyScheduleResponse> getWeeklySchedules(Long doctorId, User currentUser) {
        if (currentUser == null) {
            throw new CustomException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập!");
        }
        Long targetDoctorId = currentUser.getRole() == Role.DOCTOR ? currentUser.getId() : doctorId;

        List<User> doctors;
        if (targetDoctorId != null) {
            User doc = userRepository.findById(targetDoctorId)
                    .filter(u -> u.getRole() == Role.DOCTOR)
                    .orElseThrow(() -> new CustomException(HttpStatus.NOT_FOUND, "Không tìm thấy bác sĩ!"));
            doctors = List.of(doc);
        } else {
            doctors = userRepository.findByRoleOrderByIdAsc(Role.DOCTOR);
        }

        return doctors.stream().map(doc -> {
            List<WeeklyShiftItemDTO> items = weeklyRepository
                    .findByDoctorIdOrderByDayOfWeekAscShiftTypeAsc(doc.getId()).stream()
                    .map(ws -> WeeklyShiftItemDTO.builder()
                            .dayOfWeek(ws.getDayOfWeek())
                            .shiftType(ws.getShiftType())
                            .onCall(ws.getOnCall())
                            .active(ws.getActive())
                            .note(ws.getNote())
                            .build())
                    .collect(Collectors.toList());
            return DoctorWeeklyScheduleResponse.builder()
                    .doctorId(doc.getId())
                    .doctorName(doc.getFullName())
                    .specialty(doc.getSpecialty())
                    .shifts(items)
                    .build();
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public DoctorWeeklyScheduleResponse saveWeeklySchedule(Long doctorId, WeeklyScheduleSaveRequest request, User currentUser) {
        requireAdmin(currentUser);

        User doctor = userRepository.findById(doctorId)
                .filter(u -> u.getRole() == Role.DOCTOR)
                .orElseThrow(() -> new CustomException(HttpStatus.NOT_FOUND, "Không tìm thấy bác sĩ!"));

        // Deduplicate by (dayOfWeek, shiftType)
        Map<String, WeeklyShiftItemDTO> desiredActiveMap = new LinkedHashMap<>();
        for (WeeklyShiftItemDTO item : request.getShifts()) {
            if (Boolean.TRUE.equals(item.getActive())) {
                String key = item.getDayOfWeek().name() + "_" + item.getShiftType().name();
                desiredActiveMap.put(key, item);
            }
        }

        // Check if removing/disabling existing weekly shifts conflicts with upcoming active appointments
        List<DoctorWeeklySchedule> existing = weeklyRepository.findByDoctorIdOrderByDayOfWeekAscShiftTypeAsc(doctorId);
        List<DoctorWeeklySchedule> removedShifts = existing.stream()
                .filter(ws -> Boolean.TRUE.equals(ws.getActive()))
                .filter(ws -> !desiredActiveMap.containsKey(ws.getDayOfWeek().name() + "_" + ws.getShiftType().name()))
                .collect(Collectors.toList());

        if (!removedShifts.isEmpty()) {
            validateWeeklyRemovalNoConflict(doctor, removedShifts);
        }

        weeklyRepository.deleteByDoctorId(doctorId);
        weeklyRepository.flush();

        List<DoctorWeeklySchedule> toSave = desiredActiveMap.values().stream()
                .map(item -> DoctorWeeklySchedule.builder()
                        .doctor(doctor)
                        .dayOfWeek(item.getDayOfWeek())
                        .shiftType(item.getShiftType())
                        .onCall(Boolean.TRUE.equals(item.getOnCall()))
                        .active(true)
                        .note(item.getNote())
                        .build())
                .collect(Collectors.toList());

        weeklyRepository.saveAll(toSave);

        List<WeeklyShiftItemDTO> savedItems = toSave.stream()
                .map(ws -> WeeklyShiftItemDTO.builder()
                        .dayOfWeek(ws.getDayOfWeek())
                        .shiftType(ws.getShiftType())
                        .onCall(ws.getOnCall())
                        .active(ws.getActive())
                        .note(ws.getNote())
                        .build())
                .collect(Collectors.toList());

        return DoctorWeeklyScheduleResponse.builder()
                .doctorId(doctor.getId())
                .doctorName(doctor.getFullName())
                .specialty(doctor.getSpecialty())
                .shifts(savedItems)
                .build();
    }

    private void validateWeeklyRemovalNoConflict(User doctor, List<DoctorWeeklySchedule> removedShifts) {
        List<Appointment> upcoming = appointmentRepository
                .findByDoctorIdAndAppointmentDateGreaterThanEqualAndStatusIn(
                        doctor.getId(), LocalDate.now(), ACTIVE_APPOINTMENT_STATUSES);
        if (upcoming.isEmpty()) {
            return;
        }

        Set<String> removedKeys = removedShifts.stream()
                .map(ws -> ws.getDayOfWeek().name() + "_" + ws.getShiftType().name())
                .collect(Collectors.toSet());

        List<Appointment> conflicts = new ArrayList<>();
        for (Appointment apt : upcoming) {
            Optional<ShiftType> aptShift = ShiftType.fromTime(apt.getAppointmentTime());
            if (aptShift.isEmpty()) continue;

            String key = apt.getAppointmentDate().getDayOfWeek().name() + "_" + aptShift.get().name();
            if (!removedKeys.contains(key)) continue;

            // Check if there is an approved EXTRA_SHIFT/ON_CALL_DUTY covering this specific date+shift
            List<DoctorScheduleOverride> dayOverrides = overrideRepository
                    .findByDoctorIdAndWorkDateAndStatus(doctor.getId(), apt.getAppointmentDate(), OverrideStatus.APPROVED);
            boolean coveredByExtra = dayOverrides.stream().anyMatch(ov ->
                    (ov.getOverrideType() == OverrideType.EXTRA_SHIFT || ov.getOverrideType() == OverrideType.ON_CALL_DUTY)
                            && ov.getShiftType() == aptShift.get());
            if (!coveredByExtra) {
                conflicts.add(apt);
            }
        }

        if (!conflicts.isEmpty()) {
            throw buildConflictException(doctor.getFullName(), conflicts, "gỡ ca làm cố định");
        }
    }

    private void validateDayOffNoConflict(User doctor, LocalDate workDate, ShiftType shiftType) {
        List<Appointment> dayAppointments = appointmentRepository
                .findByDoctorIdAndAppointmentDateAndStatusIn(doctor.getId(), workDate, ACTIVE_APPOINTMENT_STATUSES);
        if (dayAppointments.isEmpty()) {
            return;
        }

        List<Appointment> conflicts = dayAppointments.stream()
                .filter(apt -> shiftType == null || shiftType.containsTime(apt.getAppointmentTime()))
                .collect(Collectors.toList());

        if (!conflicts.isEmpty()) {
            throw buildConflictException(doctor.getFullName(), conflicts, "cho phép nghỉ ngày " + workDate);
        }
    }

    private CustomException buildConflictException(String doctorName, List<Appointment> conflicts, String actionLabel) {
        String detail = conflicts.stream()
                .limit(5)
                .map(a -> String.format("%s (%s %s - BN: %s)",
                        a.getAppointmentCode(), a.getAppointmentDate(), a.getAppointmentTime(), a.getPatientName()))
                .collect(Collectors.joining(", "));
        String more = conflicts.size() > 5 ? " và " + (conflicts.size() - 5) + " lịch khác" : "";
        return new CustomException(
                HttpStatus.CONFLICT,
                String.format("Không thể %s cho %s vì còn %d lịch hẹn đang hoạt động: %s%s. Vui lòng chuyển bác sĩ hoặc hủy các lịch hẹn này trước!",
                        actionLabel, doctorName, conflicts.size(), detail, more)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<ScheduleOverrideResponse> getOverrides(OverrideStatus status, Long doctorId, User currentUser) {
        if (currentUser == null) {
            throw new CustomException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập!");
        }
        List<DoctorScheduleOverride> list;
        if (currentUser.getRole() == Role.DOCTOR) {
            list = overrideRepository.findByDoctorIdOrderByWorkDateDescCreatedAtDesc(currentUser.getId());
        } else if (doctorId != null) {
            list = overrideRepository.findByDoctorIdOrderByWorkDateDescCreatedAtDesc(doctorId);
        } else if (status != null) {
            list = overrideRepository.findByStatusOrderByCreatedAtDesc(status);
        } else {
            list = overrideRepository.findAllByOrderByCreatedAtDesc();
        }

        if (status != null && (currentUser.getRole() == Role.DOCTOR || doctorId != null)) {
            list = list.stream().filter(ov -> ov.getStatus() == status).collect(Collectors.toList());
        }

        return list.stream().map(this::mapOverrideToResponse).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ScheduleOverrideResponse createOverride(ScheduleOverrideCreateRequest request, User currentUser) {
        if (currentUser == null) {
            throw new CustomException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập!");
        }

        boolean isAdmin = currentUser.getRole() == Role.ADMIN;
        boolean isDoctor = currentUser.getRole() == Role.DOCTOR;
        if (!isAdmin && !isDoctor) {
            throw new CustomException(HttpStatus.FORBIDDEN, "Bạn không có quyền thao tác lịch làm việc!");
        }

        Long targetDoctorId = isDoctor ? currentUser.getId() : request.getDoctorId();
        if (targetDoctorId == null) {
            throw new CustomException(HttpStatus.BAD_REQUEST, "Vui lòng chọn bác sĩ!");
        }

        User doctor = userRepository.findById(targetDoctorId)
                .filter(u -> u.getRole() == Role.DOCTOR)
                .orElseThrow(() -> new CustomException(HttpStatus.NOT_FOUND, "Không tìm thấy bác sĩ!"));

        if ((request.getOverrideType() == OverrideType.EXTRA_SHIFT || request.getOverrideType() == OverrideType.ON_CALL_DUTY)
                && request.getShiftType() == null) {
            throw new CustomException(HttpStatus.BAD_REQUEST, "Vui lòng chọn ca làm việc (Sáng / Chiều / Tối)!");
        }

        if (isAdmin && request.getOverrideType() == OverrideType.DAY_OFF) {
            validateDayOffNoConflict(doctor, request.getWorkDate(), request.getShiftType());
        }

        DoctorScheduleOverride override = DoctorScheduleOverride.builder()
                .doctor(doctor)
                .workDate(request.getWorkDate())
                .shiftType(request.getShiftType())
                .overrideType(request.getOverrideType())
                .status(isAdmin ? OverrideStatus.APPROVED : OverrideStatus.PENDING)
                .reason(request.getReason())
                .requestedBy(currentUser)
                .reviewedBy(isAdmin ? currentUser : null)
                .build();

        DoctorScheduleOverride saved = overrideRepository.save(override);

        if (isDoctor) {
            try {
                String shiftLabel = saved.getShiftType() != null ? saved.getShiftType().getDisplayName() : "Cả ngày";
                notificationService.createAndSend(Notification.builder()
                        .title("Yêu cầu thay đổi lịch làm mới")
                        .message(doctor.getFullName() + " gửi yêu cầu " + labelOverrideType(saved.getOverrideType())
                                + " ngày " + saved.getWorkDate() + " (" + shiftLabel + ").")
                        .type(NotificationType.SYSTEM_REMINDER)
                        .recipientRole(Role.ADMIN)
                        .referenceId(saved.getId())
                        .read(false)
                        .build());
            } catch (Exception e) {
                log.warn("Không thể gửi thông báo yêu cầu đổi ca tới Admin: {}", e.getMessage());
            }
        }

        return mapOverrideToResponse(saved);
    }

    @Override
    @Transactional
    public ScheduleOverrideResponse reviewOverride(Long id, ScheduleOverrideReviewRequest request, User adminUser) {
        requireAdmin(adminUser);

        if (request.getStatus() != OverrideStatus.APPROVED && request.getStatus() != OverrideStatus.REJECTED) {
            throw new CustomException(HttpStatus.BAD_REQUEST, "Trạng thái duyệt chỉ chấp nhận APPROVED hoặc REJECTED!");
        }

        DoctorScheduleOverride ov = overrideRepository.findById(id)
                .orElseThrow(() -> new CustomException(HttpStatus.NOT_FOUND, "Không tìm thấy yêu cầu lịch làm việc!"));

        if (request.getStatus() == OverrideStatus.APPROVED && ov.getOverrideType() == OverrideType.DAY_OFF) {
            validateDayOffNoConflict(ov.getDoctor(), ov.getWorkDate(), ov.getShiftType());
        }

        ov.setStatus(request.getStatus());
        ov.setAdminNote(request.getAdminNote());
        ov.setReviewedBy(adminUser);

        DoctorScheduleOverride saved = overrideRepository.save(ov);

        try {
            String statusVi = saved.getStatus() == OverrideStatus.APPROVED ? "đã được duyệt" : "đã bị từ chối";
            notificationService.createAndSend(Notification.builder()
                    .recipient(saved.getDoctor())
                    .title("Kết quả duyệt yêu cầu lịch làm")
                    .message("Yêu cầu " + labelOverrideType(saved.getOverrideType()) + " ngày " + saved.getWorkDate()
                            + " của bạn " + statusVi + "."
                            + (saved.getAdminNote() != null && !saved.getAdminNote().isBlank()
                            ? " Ghi chú: " + saved.getAdminNote() : ""))
                    .type(NotificationType.SYSTEM_REMINDER)
                    .referenceId(saved.getId())
                    .read(false)
                    .build());
        } catch (Exception e) {
            log.warn("Không thể gửi thông báo duyệt lịch tới Bác sĩ: {}", e.getMessage());
        }

        return mapOverrideToResponse(saved);
    }

    @Override
    @Transactional
    public void deleteOverride(Long id, User currentUser) {
        if (currentUser == null) {
            throw new CustomException(HttpStatus.UNAUTHORIZED, "Vui lòng đăng nhập!");
        }
        DoctorScheduleOverride ov = overrideRepository.findById(id)
                .orElseThrow(() -> new CustomException(HttpStatus.NOT_FOUND, "Không tìm thấy bản ghi lịch trực/ngoại lệ!"));

        if (currentUser.getRole() == Role.ADMIN) {
            overrideRepository.delete(ov);
            return;
        }
        if (currentUser.getRole() == Role.DOCTOR && ov.getDoctor().getId().equals(currentUser.getId())) {
            if (ov.getStatus() != OverrideStatus.PENDING) {
                throw new CustomException(HttpStatus.BAD_REQUEST, "Chỉ có thể hủy yêu cầu đang ở trạng thái chờ duyệt!");
            }
            overrideRepository.delete(ov);
            return;
        }
        throw new CustomException(HttpStatus.FORBIDDEN, "Bạn không có quyền xóa yêu cầu này!");
    }

    @Override
    @Transactional(readOnly = true)
    public NearestSlotInfo findNearestAvailableSlotForDoctor(Long doctorId, boolean urgent) {
        LocalDate today = LocalDate.now();
        LocalDateTime minAllowed = LocalDateTime.now().plusHours(2);

        List<EffectiveShiftDTO> todayShifts = getEffectiveShifts(doctorId, today);
        boolean onCallToday = todayShifts.stream().anyMatch(EffectiveShiftDTO::isOnCall);

        for (int offset = 0; offset <= 7; offset++) {
            LocalDate date = today.plusDays(offset);
            List<EffectiveShiftDTO> shifts = (offset == 0) ? todayShifts : getEffectiveShifts(doctorId, date);
            if (shifts.isEmpty()) continue;

            List<String> booked = appointmentRepository.findBookedTimesByDoctor(doctorId, date);
            // When urgent, prefer on-call shifts first on the same day if available
            List<EffectiveShiftDTO> orderedShifts = urgent
                    ? shifts.stream().sorted((a, b) -> Boolean.compare(b.isOnCall(), a.isOnCall())).collect(Collectors.toList())
                    : shifts;

            for (EffectiveShiftDTO shift : orderedShifts) {
                for (String slot : shift.getSlots()) {
                    if (booked.contains(slot)) continue;
                    LocalDateTime slotDt = LocalDateTime.of(date, LocalTime.parse(slot, TIME_FMT));
                    if (slotDt.isAfter(minAllowed)) {
                        String label = shift.getDisplayName() + (shift.isOnCall() ? " (Trực cấp cứu)" : "");
                        return NearestSlotInfo.builder()
                                .onCallToday(onCallToday)
                                .nextAvailableDate(date)
                                .nextAvailableTime(slot)
                                .nextShiftLabel(label)
                                .build();
                    }
                }
            }
        }

        return NearestSlotInfo.builder()
                .onCallToday(onCallToday)
                .build();
    }

    private void requireAdmin(User user) {
        if (user == null || user.getRole() != Role.ADMIN) {
            throw new CustomException(HttpStatus.FORBIDDEN, "Chỉ Quản trị viên mới có quyền thực hiện thao tác này!");
        }
    }

    private List<String> extractSlots(List<EffectiveShiftDTO> shifts) {
        return shifts.stream()
                .flatMap(s -> s.getSlots().stream())
                .distinct()
                .collect(Collectors.toList());
    }

    private String labelOverrideType(OverrideType type) {
        return switch (type) {
            case ON_CALL_DUTY -> "Phân công trực cấp cứu";
            case EXTRA_SHIFT -> "Tăng ca khám";
            case DAY_OFF -> "Xin nghỉ phép";
        };
    }

    private ScheduleOverrideResponse mapOverrideToResponse(DoctorScheduleOverride ov) {
        return ScheduleOverrideResponse.builder()
                .id(ov.getId())
                .doctorId(ov.getDoctor().getId())
                .doctorName(ov.getDoctor().getFullName())
                .specialty(ov.getDoctor().getSpecialty())
                .workDate(ov.getWorkDate())
                .shiftType(ov.getShiftType())
                .shiftDisplayName(ov.getShiftType() != null ? ov.getShiftType().getDisplayName() : "Cả ngày")
                .overrideType(ov.getOverrideType())
                .status(ov.getStatus())
                .reason(ov.getReason())
                .adminNote(ov.getAdminNote())
                .requestedByName(ov.getRequestedBy() != null ? ov.getRequestedBy().getFullName() : null)
                .reviewedByName(ov.getReviewedBy() != null ? ov.getReviewedBy().getFullName() : null)
                .createdAt(ov.getCreatedAt())
                .build();
    }
}
