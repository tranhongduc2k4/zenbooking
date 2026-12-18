package com.tranhongduc2k4.zenbooking.module.schedule.repository;

import com.tranhongduc2k4.zenbooking.module.schedule.entity.DoctorScheduleOverride;
import com.tranhongduc2k4.zenbooking.module.schedule.entity.OverrideStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface DoctorScheduleOverrideRepository extends JpaRepository<DoctorScheduleOverride, Long> {

    List<DoctorScheduleOverride> findByDoctorIdAndWorkDateAndStatus(Long doctorId, LocalDate workDate, OverrideStatus status);

    List<DoctorScheduleOverride> findByWorkDateBetweenAndStatus(LocalDate start, LocalDate end, OverrideStatus status);

    List<DoctorScheduleOverride> findByDoctorIdOrderByWorkDateDescCreatedAtDesc(Long doctorId);

    List<DoctorScheduleOverride> findAllByOrderByCreatedAtDesc();

    List<DoctorScheduleOverride> findByStatusOrderByCreatedAtDesc(OverrideStatus status);
}
