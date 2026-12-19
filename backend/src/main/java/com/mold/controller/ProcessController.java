package com.mold.controller;

import com.mold.dto.ApiResponse;
import com.mold.dto.ProcessPauseRequest;
import com.mold.dto.ProcessRequest;
import com.mold.dto.SchedulePlan;
import com.mold.entity.Process;
import com.mold.entity.Process.ModuleType;
import com.mold.service.ProcessService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/processes")
@RequiredArgsConstructor
public class ProcessController {

    private final ProcessService processService;

    @GetMapping("/schedule")
    public ApiResponse<List<Process>> getSchedule() {
        return ApiResponse.success(processService.getAllScheduleProcesses());
    }

    @PutMapping("/schedule")
    public ApiResponse<Void> applySchedule(@Valid @RequestBody SchedulePlan plan) {
        processService.applySchedule(plan);
        return ApiResponse.success("排程已更新", null);
    }

    @GetMapping("/mold/{moldId}")
    public ApiResponse<List<Process>> getProcessesByMoldId(@PathVariable Long moldId) {
        return ApiResponse.success(processService.getProcessesByMoldId(moldId));
    }

    @GetMapping("/mold/{moldId}/module/{moduleType}")
    public ApiResponse<List<Process>> getProcessesByMoldIdAndModule(
            @PathVariable Long moldId,
            @PathVariable ModuleType moduleType) {
        return ApiResponse.success(processService.getProcessesByMoldIdAndModule(moldId, moduleType));
    }

    @GetMapping("/{id}")
    public ApiResponse<Process> getProcessById(@PathVariable Long id) {
        return ApiResponse.success(processService.getProcessById(id));
    }

    @PostMapping
    public ApiResponse<Process> createProcess(@Valid @RequestBody ProcessRequest request) {
        return ApiResponse.success("工序创建成功", processService.createProcess(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<Process> updateProcess(@PathVariable Long id, @Valid @RequestBody ProcessRequest request) {
        return ApiResponse.success("工序更新成功", processService.updateProcess(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteProcess(@PathVariable Long id) {
        processService.deleteProcess(id);
        return ApiResponse.success("工序删除成功", null);
    }

    @PostMapping("/{id}/start")
    public ApiResponse<Process> startProcess(@PathVariable Long id) {
        return ApiResponse.success("工序开始成功", processService.startProcess(id));
    }

    @PostMapping("/{id}/pause")
    public ApiResponse<Process> pauseProcess(
            @PathVariable Long id,
            @RequestBody(required = false) ProcessPauseRequest request) {
        String reason = request != null ? request.getReason() : null;
        return ApiResponse.success("工序已暂停", processService.pauseProcess(id, reason));
    }

    @PostMapping("/{id}/resume")
    public ApiResponse<Process> resumeProcess(@PathVariable Long id) {
        return ApiResponse.success("工序已恢复", processService.resumeProcess(id));
    }

    @PostMapping("/{id}/complete")
    public ApiResponse<Process> completeProcess(@PathVariable Long id) {
        return ApiResponse.success("工序完成成功", processService.completeProcess(id));
    }
}
