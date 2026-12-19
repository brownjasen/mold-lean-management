package com.mold.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.mold.entity.Process.ModuleType;
import com.mold.entity.Process.ProcessStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ProcessRequest {

    @NotNull(message = "模具ID不能为空")
    private Long moldId;

    @NotBlank(message = "工序名称不能为空")
    private String name;

    @NotNull(message = "模块类型不能为空")
    private ModuleType moduleType;

    private String operator;

    private ProcessStatus status;

    private String machineCode;

    private Double plannedHours;

    private LocalDateTime plannedStart;

    private LocalDateTime plannedEnd;

    private String exceptionNote;

    // 更新时省略日期保留旧值，显式传 null 则清除日期。
    @JsonIgnore
    private boolean plannedStartProvided;

    @JsonIgnore
    private boolean plannedEndProvided;

    public void setPlannedStart(LocalDateTime plannedStart) {
        this.plannedStart = plannedStart;
        this.plannedStartProvided = true;
    }

    public void setPlannedEnd(LocalDateTime plannedEnd) {
        this.plannedEnd = plannedEnd;
        this.plannedEndProvided = true;
    }
}
