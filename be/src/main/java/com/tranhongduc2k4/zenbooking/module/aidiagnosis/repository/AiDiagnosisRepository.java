package com.tranhongduc2k4.zenbooking.module.aidiagnosis.repository;

import com.tranhongduc2k4.zenbooking.module.aidiagnosis.entity.AiDiagnosisRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AiDiagnosisRepository extends JpaRepository<AiDiagnosisRecord, Long> {
    List<AiDiagnosisRecord> findByPatientIdOrderByCreatedAtDesc(Long patientId);
}
