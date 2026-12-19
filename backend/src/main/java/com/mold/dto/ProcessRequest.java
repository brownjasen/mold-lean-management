package com.mold.dto;

import com.mold.entity.Process.ModuleType;
import com.mold.entity.Process.ProcessStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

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
}
