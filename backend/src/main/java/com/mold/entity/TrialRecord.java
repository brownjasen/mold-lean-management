package com.mold.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "trial_record")
public class TrialRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "mold_id", nullable = false)
    private Long moldId;

    @Column(name = "trial_round", nullable = false, length = 20)
    private String trialRound;

    @Column(name = "trial_date")
    private LocalDateTime trialDate;

    @Column(name = "machine_code", length = 50)
    private String machineCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TrialResult result = TrialResult.FAIL;

    @Column(name = "defect_summary", length = 500)
    private String defectSummary;

    @Column(name = "root_cause", length = 500)
    private String rootCause;

    @Column(name = "corrective_action", length = 500)
    private String correctiveAction;

    @Column(length = 50)
    private String owner;

    @Enumerated(EnumType.STRING)
    @Column(name = "issue_status", nullable = false, length = 20)
    private IssueStatus issueStatus = IssueStatus.OPEN;

    @Lob
    @Column(name = "photo_url", columnDefinition = "LONGTEXT")
    private String photoUrl;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (trialDate == null) {
            trialDate = LocalDateTime.now();
        }
        if (issueStatus == null) {
            issueStatus = result == TrialResult.PASS ? IssueStatus.CLOSED : IssueStatus.OPEN;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public enum TrialResult {
        PASS,
        CONDITIONAL,
        FAIL
    }

    public enum IssueStatus {
        OPEN,
        IN_REPAIR,
        VERIFIED,
        CLOSED
    }
}
