package com.mold.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.List;

public record SchedulePlan(@NotEmpty List<@NotNull @Valid Change> changes) {
    public record Change(
            @NotNull Long id,
            @NotNull Long moldId,
            @NotBlank String machineCode,
            Double plannedHours,
            LocalDateTime previousStart,
            LocalDateTime previousEnd,
            LocalDateTime dueDate,
            Integer priority,
            @NotNull LocalDateTime start,
            @NotNull LocalDateTime end
    ) {}
}
