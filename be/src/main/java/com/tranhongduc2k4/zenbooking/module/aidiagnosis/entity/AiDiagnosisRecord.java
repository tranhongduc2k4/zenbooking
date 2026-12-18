package com.tranhongduc2k4.zenbooking.module.aidiagnosis.entity;

import com.tranhongduc2k4.zenbooking.module.user.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "ai_diagnoses")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiDiagnosisRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_id")
    private User patient;

    @Column(name = "symptoms_text", columnDefinition = "TEXT")
    private String symptomsText;

    @Column(name = "selected_symptoms", columnDefinition = "TEXT")
    private String selectedSymptoms;

    @Column(name = "tooth_area", length = 120)
    private String toothArea;

    @Column(name = "pain_level")
    private Integer painLevel;

    @Column(name = "duration", length = 80)
    private String duration;

    @Column(name = "has_image", nullable = false)
    @Builder.Default
    private Boolean hasImage = false;

    @Column(name = "urgency_level", nullable = false, length = 20)
    private String urgencyLevel;

    @Column(name = "urgency_label", length = 100)
    private String urgencyLabel;

    @Column(name = "possible_conditions_json", columnDefinition = "TEXT")
    private String possibleConditionsJson;

    @Column(name = "recommended_specialty", length = 150)
    private String recommendedSpecialty;

    @Column(name = "recommended_services_json", columnDefinition = "TEXT")
    private String recommendedServicesJson;

    @Column(name = "recommended_doctor_id")
    private Long recommendedDoctorId;

    @Column(name = "recommended_doctor_name", length = 120)
    private String recommendedDoctorName;

    @Column(name = "advice", columnDefinition = "TEXT")
    private String advice;

    @Column(name = "overall_advice", columnDefinition = "TEXT")
    private String overallAdvice;

    @Column(name = "possible_causes_json", columnDefinition = "TEXT")
    private String possibleCausesJson;

    @Column(name = "pain_relief_tips_json", columnDefinition = "TEXT")
    private String painReliefTipsJson;

    @Column(name = "things_to_avoid_json", columnDefinition = "TEXT")
    private String thingsToAvoidJson;

    @Column(name = "before_visit_tips_json", columnDefinition = "TEXT")
    private String beforeVisitTipsJson;

    @Column(name = "booking_summary_note", columnDefinition = "TEXT")
    private String bookingSummaryNote;

    @Column(name = "ai_source", length = 40)
    private String aiSource;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.hasImage == null) {
            this.hasImage = false;
        }
    }
}
