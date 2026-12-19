package com.mold.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "process")
public class Process {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mold_id", nullable = false)
    @JsonIgnore
    private Mold mold;

    @JsonProperty("moldId")
    public Long getMoldId() {
        return mold != null ? mold.getId() : null;
    }

    @JsonProperty("moldCode")
    public String getMoldCode() {
        return mold != null ? mold.getMoldCode() : null;
    }

    @Column(nullable = false, length = 50)
    private String name;

    @Column(nullable = false, length = 30)
    @Enumerated(EnumType.STRING)
    private ModuleType moduleType;

    @Column(length = 50)
    private String operator;

    @Column(name = "machine_code", length = 50)
    private String machineCode;

    @Column(name = "planned_hours")
    private Double plannedHours;

    @Column(name = "actual_hours")
    private Double actualHours;

    @Column(name = "planned_start")
    private LocalDateTime plannedStart;

    @Column(name = "planned_end")
    private LocalDateTime plannedEnd;

    @Column(nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private ProcessStatus status = ProcessStatus.PENDING;

    @Column(name = "start_time")
    private LocalDateTime startTime;

    @Column(name = "paused_at")
    private LocalDateTime pausedAt;

    @Column(name = "end_time")
    private LocalDateTime endTime;

    @Column(name = "accumulated_minutes")
    private Long accumulatedMinutes = 0L;

    @Column(name = "exception_note", length = 500)
    private String exceptionNote;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
        if (accumulatedMinutes == null) {
            accumulatedMinutes = 0L;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public enum ModuleType {
        FRAME,       // 模架
        MAIN_PARTS,  // 三大件
        ACCESSORIES, // 辅料
        ASSEMBLY,    // 组装
        TESTING,     // 试模
        REPAIR       // 返修
    }

    public enum ProcessStatus {
        PENDING,
        PROCESSING,
        PAUSED,
        COMPLETED
    }
}
