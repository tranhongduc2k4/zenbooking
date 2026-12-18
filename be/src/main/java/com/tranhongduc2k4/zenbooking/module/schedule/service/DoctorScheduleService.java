package com.tranhongduc2k4.zenbooking.module.schedule.service;

import com.tranhongduc2k4.zenbooking.module.schedule.dto.*;
import com.tranhongduc2k4.zenbooking.module.schedule.entity.OverrideStatus;
import com.tranhongduc2k4.zenbooking.module.user.entity.User;

import java.time.LocalDate;
import java.util.List;

public interface DoctorScheduleService {

    List<EffectiveShiftDTO> getEffectiveShifts(Long doctorId, LocalDate date);

    boolean isDoctorWorkingAt(Long doctorId, LocalDate date, String hhmm);

    long countDoctorsWorkingAt(LocalDate date, String hhmm);

    BookingAvailabilityResponse getBookingAvailability(Long doctorId, LocalDate date);

    List<DoctorDateScheduleDTO> getDoctorsOnDate(LocalDate date);

    List<DoctorDateScheduleDTO> getRoster(LocalDate startDate, LocalDate endDate, Long doctorId);

    List<DoctorWeeklyScheduleResponse> getWeeklySchedules(Long doctorId, User currentUser);

    DoctorWeeklyScheduleResponse saveWeeklySchedule(Long doctorId, WeeklyScheduleSaveRequest request, User currentUser);

    List<ScheduleOverrideResponse> getOverrides(OverrideStatus status, Long doctorId, User currentUser);

    ScheduleOverrideResponse createOverride(ScheduleOverrideCreateRequest request, User currentUser);

    ScheduleOverrideResponse reviewOverride(Long id, ScheduleOverrideReviewRequest request, User adminUser);

    void deleteOverride(Long id, User currentUser);

    NearestSlotInfo findNearestAvailableSlotForDoctor(Long doctorId, boolean urgent);
}
