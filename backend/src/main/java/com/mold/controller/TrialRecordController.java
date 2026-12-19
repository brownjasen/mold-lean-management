package com.mold.controller;

import com.mold.dto.ApiResponse;
import com.mold.dto.TrialRecordRequest;
import com.mold.entity.TrialRecord;
import com.mold.entity.TrialRecord.IssueStatus;
import com.mold.service.TrialRecordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Tag(name = "试模与修模闭环", description = "T0/T1/T2 试模记录及缺陷整改验收接口")
@RestController
@RequestMapping("/trials")
@RequiredArgsConstructor
public class TrialRecordController {

    private final TrialRecordService trialRecordService;

    @Operation(summary = "获取模具试模记录")
    @GetMapping("/mold/{moldId}")
    public ApiResponse<List<TrialRecord>> getByMoldId(@PathVariable Long moldId) {
        return ApiResponse.success(trialRecordService.getByMoldId(moldId));
    }

    @Operation(summary = "新增试模记录")
    @PostMapping
    public ApiResponse<TrialRecord> create(@Valid @RequestBody TrialRecordRequest request,
                                           HttpServletRequest httpRequest) {
        if (!httpRequest.isUserInRole("ADMIN")) {
            // 操作员只登记试模结论，由服务按结论确定初始状态。
            request.setIssueStatus(null);
        }
        return ApiResponse.success("试模记录已登记", trialRecordService.create(request));
    }

    @Operation(summary = "更新试模记录")
    @PutMapping("/{id}")
    public ApiResponse<TrialRecord> update(@PathVariable Long id, @Valid @RequestBody TrialRecordRequest request) {
        return ApiResponse.success("试模记录已更新", trialRecordService.update(id, request));
    }

    @Operation(summary = "流转修模问题状态")
    @PatchMapping("/{id}/status")
    public ApiResponse<TrialRecord> updateStatus(@PathVariable Long id, @RequestBody Map<String, String> body) {
        IssueStatus status = IssueStatus.valueOf(body.get("issueStatus"));
        return ApiResponse.success("状态已更新", trialRecordService.updateIssueStatus(id, status));
    }

    @Operation(summary = "删除试模记录")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        trialRecordService.delete(id);
        return ApiResponse.success("试模记录已删除", null);
    }
}
