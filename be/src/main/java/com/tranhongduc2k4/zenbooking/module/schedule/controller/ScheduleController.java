package com.tranhongduc2k4.zenbooking.module.schedule.controller;

import com.tranhongduc2k4.zenbooking.common.security.CustomUserDetails;
import com.tranhongduc2k4.zenbooking.module.schedule.dto.*;
import com.tranhongduc2k4.zenbooking.module.schedule.entity.OverrideStatus;
import com.tranhongduc2k4.zenbooking.module.schedule.service.DoctorScheduleService;
import com.tranhongduc2k4.zenbooking.module.user.entity.User;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/schedules")
@RequiredArgsConstructor
public class ScheduleController {

    private final DoctorScheduleService scheduleService;

    @GetMapping("/availability")
    public ResponseEntity<BookingAvailabilityResponse> getBookingAvailability(
            @RequestParam(required = false) Long doctorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(scheduleService.getBookingAvailability(doctorId, date));
    }

    @GetMapping("/doctors-on-date")
    public ResponseEntity<List<DoctorDateScheduleDTO>> getDoctorsOnDate(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(scheduleService.getDoctorsOnDate(date));
    }

    @GetMapping("/roster")
    public ResponseEntity<List<DoctorDateScheduleDTO>> getRoster(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long doctorId
    ) {
        return ResponseEntity.ok(scheduleService.getRoster(startDate, endDate, doctorId));
    }

    @GetMapping("/weekly")
    public ResponseEntity<List<DoctorWeeklyScheduleResponse>> getWeeklySchedules(
            @RequestParam(required = false) Long doctorId,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        User currentUser = userDetails != null ? userDetails.getUser() : null;
        return ResponseEntity.ok(scheduleService.getWeeklySchedules(doctorId, currentUser));
    }

    @PutMapping("/weekly/{doctorId}")
    public ResponseEntity<DoctorWeeklyScheduleResponse> saveWeeklySchedule(
            @PathVariable Long doctorId,
            @Valid @RequestBody WeeklyScheduleSaveRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        User currentUser = userDetails != null ? userDetails.getUser() : null;
        return ResponseEntity.ok(scheduleService.saveWeeklySchedule(doctorId, request, currentUser));
    }

    @GetMapping("/overrides")
    public ResponseEntity<List<ScheduleOverrideResponse>> getOverrides(
            @RequestParam(required = false) OverrideStatus status,
            @RequestParam(required = false) Long doctorId,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        User currentUser = userDetails != null ? userDetails.getUser() : null;
        return ResponseEntity.ok(scheduleService.getOverrides(status, doctorId, currentUser));
    }

    @PostMapping("/overrides")
    public ResponseEntity<ScheduleOverrideResponse> createOverride(
            @Valid @RequestBody ScheduleOverrideCreateRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        User currentUser = userDetails != null ? userDetails.getUser() : null;
        return ResponseEntity.status(HttpStatus.CREATED).body(scheduleService.createOverride(request, currentUser));
    }

    @PatchMapping("/overrides/{id}/review")
    public ResponseEntity<ScheduleOverrideResponse> reviewOverride(
            @PathVariable Long id,
            @Valid @RequestBody ScheduleOverrideReviewRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        User currentUser = userDetails != null ? userDetails.getUser() : null;
        return ResponseEntity.ok(scheduleService.reviewOverride(id, request, currentUser));
    }

    @DeleteMapping("/overrides/{id}")
    public ResponseEntity<Map<String, String>> deleteOverride(
            @PathVariable Long id,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        User currentUser = userDetails != null ? userDetails.getUser() : null;
        scheduleService.deleteOverride(id, currentUser);
        return ResponseEntity.ok(Map.of("message", "Đã xóa yêu cầu lịch làm việc!"));
    }
}
