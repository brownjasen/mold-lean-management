package com.mold.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class BlueprintRequest {

    @NotNull(message = "模具ID不能为空")
    private Long moldId;

    @NotBlank(message = "图纸名称不能为空")
    private String name;

    @NotBlank(message = "版本号不能为空")
    private String version;

    private String url;
}
