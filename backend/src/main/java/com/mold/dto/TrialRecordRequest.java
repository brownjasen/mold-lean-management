package com.mold.dto;

import com.mold.entity.TrialRecord.IssueStatus;
import com.mold.entity.TrialRecord.TrialResult;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class TrialRecordRequest {

    @NotNull(message = "模具ID不能为空")
    private Long moldId;

    @NotBlank(message = "试模轮次不能为空")
    private String trialRound;

    private LocalDateTime trialDate;

    private String machineCode;

    @NotNull(message = "试模结论不能为空")
    private TrialResult result;

    private String defectSummary;

    private String rootCause;

    private String correctiveAction;

    private String owner;

    private IssueStatus issueStatus;

    private String photoUrl;
}
