package com.kab.module.version.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 创建提示词版本请求 DTO。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.10 POST /prompt-versions
 */
@Data
@Schema(description = "创建提示词版本请求")
public class PromptVersionCreateDTO {

    @NotBlank(message = "版本名称不能为空")
    @Size(max = 128, message = "版本名称长度不能超过 128")
    @Schema(description = "版本名称", example = "检测提示词 v1", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @NotBlank(message = "提示词内容不能为空")
    @Size(max = 50000, message = "提示词内容长度不能超过 50000")
    @Schema(description = "提示词全文", example = "请检测图像中的所有车辆和行人...", requiredMode = Schema.RequiredMode.REQUIRED)
    private String content;

    @Schema(description = "可见性", example = "PROJECT_SHARED")
    private String visibility;
}