package com.kab.infra.security.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * 切换项目上下文请求。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.1（校验目标项目成员 ACTIVE 后重签令牌；
 * 非成员/已禁用返回 403/20003）。
 */
@Schema(description = "切换项目请求")
public class SwitchProjectRequest {

    @Schema(description = "目标项目 ID", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "项目 ID 不能为空")
    @Positive(message = "项目 ID 必须为正数")
    private Long projectId;

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }
}
