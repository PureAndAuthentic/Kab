package com.kab.module.account.controller;

import com.kab.common.api.Result;
import com.kab.infra.security.service.AuthService;
import com.kab.module.account.service.ProjectService;
import com.kab.module.account.vo.ProjectMemberVO;
import com.kab.module.account.vo.ProjectVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 项目管理接口（I2 账号成员模块）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.2（项目 CRUD、成员管理、切换项目重签令牌）。
 */
@RestController
@RequestMapping("/api/v1/projects")
@Tag(name = "I2-项目管理", description = "项目创建、查询、更新、归档、成员管理、切换项目")
public class ProjectController {

    private final ProjectService projectService;
    private final AuthService authService;

    public ProjectController(ProjectService projectService, AuthService authService) {
        this.projectService = projectService;
        this.authService = authService;
    }

    @Operation(summary = "创建项目", description = "仅种子管理员可创建；创建者自动成为 OWNER")
    @PostMapping
    public Result<ProjectVO> createProject(@Valid @RequestBody CreateRequest request) {
        return Result.ok(projectService.createProject(request.name(), request.description()));
    }

    @Operation(summary = "我的项目列表", description = "返回当前用户有权访问的所有项目（含角色）")
    @GetMapping
    public Result<List<ProjectVO>> listMyProjects() {
        return Result.ok(projectService.listMyProjects());
    }

    @Operation(summary = "项目详情", description = "需为项目成员")
    @GetMapping("/{projectId}")
    public Result<ProjectVO> getProject(@PathVariable Long projectId) {
        return Result.ok(projectService.getProject(projectId));
    }

    @Operation(summary = "更新项目", description = "需 OWNER/ADMIN 权限")
    @PutMapping("/{projectId}")
    public Result<ProjectVO> updateProject(@PathVariable Long projectId, @Valid @RequestBody UpdateRequest request) {
        return Result.ok(projectService.updateProject(projectId, request.name(), request.description()));
    }

    @Operation(summary = "归档/激活项目", description = "需 OWNER 权限")
    @PatchMapping("/{projectId}/archive")
    public Result<Void> archiveProject(@PathVariable Long projectId, @RequestParam boolean archived) {
        projectService.archiveProject(projectId, archived);
        return Result.ok();
    }

    @Operation(summary = "项目成员列表", description = "需为项目成员")
    @GetMapping("/{projectId}/members")
    public Result<List<ProjectMemberVO>> listMembers(@PathVariable Long projectId) {
        return Result.ok(projectService.listMembers(projectId));
    }

    @Operation(summary = "添加/更新成员", description = "需 OWNER/ADMIN 权限")
    @PostMapping("/{projectId}/members")
    public Result<ProjectMemberVO> addOrUpdateMember(@PathVariable Long projectId,
                                                      @Valid @RequestBody MemberRequest request) {
        return Result.ok(projectService.addOrUpdateMember(projectId, request.userId(), request.role()));
    }

    @Operation(summary = "移除成员", description = "需 OWNER/ADMIN 权限；不可移除最后一个 OWNER")
    @DeleteMapping("/{projectId}/members/{userId}")
    public Result<Void> removeMember(@PathVariable Long projectId, @PathVariable Long userId) {
        projectService.removeMember(projectId, userId);
        return Result.ok();
    }

    @Operation(summary = "切换项目", description = "校验成员有效后重签令牌（返回新 access/refresh token）")
    @PostMapping("/{projectId}/switch")
    public Result<AuthService.IssuedSession> switchProject(@PathVariable Long projectId) {
        return Result.ok(projectService.switchProject(projectId));
    }

    /* ==================== DTO ==================== */

    public record CreateRequest(
            @NotBlank @Size(max = 128) String name,
            @Size(max = 512) String description
    ) {}

    public record UpdateRequest(
            @Size(max = 128) String name,
            @Size(max = 512) String description
    ) {}

    public record MemberRequest(
            @NotNull Long userId,
            @NotNull com.kab.common.enums.ProjectRole role
    ) {}
}