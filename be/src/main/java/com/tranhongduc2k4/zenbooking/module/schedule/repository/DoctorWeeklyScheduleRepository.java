package com.tranhongduc2k4.zenbooking.module.schedule.repository;

import com.tranhongduc2k4.zenbooking.module.schedule.entity.DoctorWeeklySchedule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.DayOfWeek;
import java.util.List;

@Repository
public interface DoctorWeeklyScheduleRepository extends JpaRepository<DoctorWeeklySchedule, Long> {

    List<DoctorWeeklySchedule> findByDoctorIdOrderByDayOfWeekAscShiftTypeAsc(Long doctorId);

    List<DoctorWeeklySchedule> findByDoctorIdAndDayOfWeekAndActiveTrue(Long doctorId, DayOfWeek dayOfWeek);

    List<DoctorWeeklySchedule> findByActiveTrue();

    void deleteByDoctorId(Long doctorId);
}
