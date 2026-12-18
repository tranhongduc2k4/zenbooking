package com.tranhongduc2k4.zenbooking.module.appointment.repository;

import com.tranhongduc2k4.zenbooking.module.appointment.entity.Appointment;
import com.tranhongduc2k4.zenbooking.module.appointment.entity.AppointmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    boolean existsByAppointmentCode(String appointmentCode);

    List<Appointment> findByPatientIdOrderByAppointmentDateDescAppointmentTimeDesc(Long patientId);

    List<Appointment> findByPatientPhoneOrderByAppointmentDateDescAppointmentTimeDesc(String patientPhone);

    List<Appointment> findByDoctorIdOrderByAppointmentDateDescAppointmentTimeDesc(Long doctorId);

    List<Appointment> findByDoctorIdAndAppointmentDateAndStatusIn(
            Long doctorId, LocalDate date, List<AppointmentStatus> statuses);

    List<Appointment> findByDoctorIdAndAppointmentDateGreaterThanEqualAndStatusIn(
            Long doctorId, LocalDate fromDate, List<AppointmentStatus> statuses);

    List<Appointment> findAllByOrderByAppointmentDateDescAppointmentTimeDesc();

    List<Appointment> findByStatusOrderByAppointmentDateDescAppointmentTimeDesc(AppointmentStatus status);

    List<Appointment> findByAppointmentDateOrderByAppointmentTimeAsc(LocalDate date);

    long countByStatus(AppointmentStatus status);

    long countByAppointmentDate(LocalDate date);

    boolean existsByDoctorIdAndAppointmentDateAndAppointmentTimeAndStatusIn(
            Long doctorId, LocalDate appointmentDate, String appointmentTime, List<AppointmentStatus> statuses);

    long countByAppointmentDateAndAppointmentTimeAndStatusIn(
            LocalDate appointmentDate, String appointmentTime, List<AppointmentStatus> statuses);

    @Query("SELECT DISTINCT a.appointmentTime FROM Appointment a WHERE " +
           "a.doctor IS NOT NULL AND a.doctor.id = :doctorId AND " +
           "a.appointmentDate = :date AND " +
           "a.status IN ('PENDING', 'CONFIRMED')")
    List<String> findBookedTimesByDoctor(@Param("doctorId") Long doctorId, @Param("date") LocalDate date);

    @Query("SELECT a.appointmentTime, count(a.id) FROM Appointment a WHERE " +
           "a.appointmentDate = :date AND " +
           "a.status IN ('PENDING', 'CONFIRMED') " +
           "GROUP BY a.appointmentTime")
    List<Object[]> countBookedAppointmentsByTimeOnDate(@Param("date") LocalDate date);

    @Query("SELECT a FROM Appointment a WHERE " +
           "(:status IS NULL OR a.status = :status) AND " +
           "(:date IS NULL OR a.appointmentDate = :date) AND " +
           "(:doctorId IS NULL OR (a.doctor IS NOT NULL AND a.doctor.id = :doctorId)) AND " +
           "(:search IS NULL OR LOWER(a.patientName) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           " LOWER(a.patientPhone) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           " LOWER(a.appointmentCode) LIKE LOWER(CONCAT('%', :search, '%')) OR " +
           " LOWER(a.serviceName) LIKE LOWER(CONCAT('%', :search, '%'))) " +
           "ORDER BY a.appointmentDate DESC, a.appointmentTime DESC")
    List<Appointment> searchAppointments(
            @Param("status") AppointmentStatus status,
            @Param("date") LocalDate date,
            @Param("doctorId") Long doctorId,
            @Param("search") String search
    );

    @Query("SELECT a FROM Appointment a WHERE " +
           "(:startDate IS NULL OR a.appointmentDate >= :startDate) AND " +
           "(:endDate IS NULL OR a.appointmentDate <= :endDate) AND " +
           "(:doctorId IS NULL OR (a.doctor IS NOT NULL AND a.doctor.id = :doctorId)) AND " +
           "(:serviceId IS NULL OR (a.service IS NOT NULL AND a.service.id = :serviceId)) " +
           "ORDER BY a.appointmentDate ASC, a.appointmentTime ASC")
    List<Appointment> findForRevenueReport(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("doctorId") Long doctorId,
            @Param("serviceId") Long serviceId
    );
}

