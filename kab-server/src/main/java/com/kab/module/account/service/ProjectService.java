package com.kab.module.account.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.kab.common.context.ProjectContext;
import com.kab.common.context.ProjectContextHolder;
import com.kab.common.enums.ErrorCode;
import com.kab.common.enums.ProjectRole;
import com.kab.common.enums.ProjectStatus;
import com.kab.common.exception.BizException;
import com.kab.infra.security.service.AuthService;
import com.kab.module.account.entity.ProjectEntity;
import com.kab.module.account.entity.ProjectMemberEntity;
import com.kab.module.account.mapper.ProjectMapper;
import com.kab.module.account.mapper.ProjectMemberMapper;
import com.kab.module.account.vo.ProjectVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 项目服务（I2 账号成员模块）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.2（项目 CRUD、成员管理、切换项目重签令牌）。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ProjectService {

    private final ProjectMapper projectMapper;
    private final ProjectMemberMapper projectMemberMapper;
    private final AuthService authService;

    /** 创建项目（种子管理员或拥有 project:create 权限）。 */
    @Transactional
    public ProjectVO createProject(String name, String description) {
        ProjectContext context = ProjectContextHolder.require();
        // 权限校验：种子管理员或项目级 OWNER/ADMIN 不具备创建项目权限，仅种子管理员可创建
        if (!authService.isSeedAdmin(context.userId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅种子管理员可创建项目");
        }
        if (projectMapper.selectCount(Wrappers.<ProjectEntity>lambdaQuery().eq(ProjectEntity::getName, name)) > 0) {
            throw new BizException(ErrorCode.DUPLICATE_KEY, "项目名称已存在");
        }
        ProjectEntity entity = new ProjectEntity();
        entity.setName(name);
        entity.setDescription(description);
        entity.setStatus(ProjectStatus.ACTIVE);
        projectMapper.insert(entity);

        // 创建者自动成为 OWNER
        ProjectMemberEntity member = new ProjectMemberEntity();
        member.setProjectId(entity.getId());
        member.setUserId(context.userId());
        member.setRole(ProjectRole.OWNER);
        member.setStatus(com.kab.common.enums.MemberStatus.ACTIVE);
        projectMemberMapper.insert(member);

        log.info("用户 {} 创建项目 {} (id={})", context.userId(), name, entity.getId());
        return toVO(entity, Set.of(ProjectRole.OWNER));
    }

    /** 查询当前用户可访问的项目列表。 */
    public List<ProjectVO> listMyProjects() {
        ProjectContext context = ProjectContextHolder.require();
        List<ProjectMemberEntity> members = projectMemberMapper.selectList(
                Wrappers.<ProjectMemberEntity>lambdaQuery()
                        .eq(ProjectMemberEntity::getUserId, context.userId())
                        .eq(ProjectMemberEntity::getStatus, com.kab.common.enums.MemberStatus.ACTIVE));
        if (members.isEmpty()) {
            return List.of();
        }
        List<Long> projectIds = members.stream().map(ProjectMemberEntity::getProjectId).toList();
        List<ProjectEntity> projects = projectMapper.selectBatchIds(projectIds).stream()
                .filter(p -> p.getStatus() == ProjectStatus.ACTIVE)
                .toList();
        return projects.stream().map(p -> {
            ProjectMemberEntity m = members.stream().filter(x -> x.getProjectId().equals(p.getId())).findFirst().orElse(null);
            return toVO(p, m == null ? Set.of() : Set.of(m.getRole()));
        }).collect(Collectors.toList());
    }

    /** 根据 ID 查询项目详情（需为项目成员）。 */
    public ProjectVO getProject(Long projectId) {
        ProjectContext context = ProjectContextHolder.require();
        ensureMember(context.userId(), projectId);
        ProjectEntity project = projectMapper.selectById(projectId);
        if (project == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "项目不存在");
        }
        ProjectMemberEntity member = projectMemberMapper.selectOne(
                Wrappers.<ProjectMemberEntity>lambdaQuery()
                        .eq(ProjectMemberEntity::getProjectId, projectId)
                        .eq(ProjectMemberEntity::getUserId, context.userId()));
        return toVO(project, member == null ? Set.of() : Set.of(member.getRole()));
    }

    /** 更新项目信息（需 OWNER/ADMIN）。 */
    @Transactional
    public ProjectVO updateProject(Long projectId, String name, String description) {
        ProjectContext context = ProjectContextHolder.require();
        requireProjectAdmin(context.userId(), projectId);
        ProjectEntity project = projectMapper.selectById(projectId);
        if (project == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "项目不存在");
        }
        if (name != null && !name.equals(project.getName())) {
            if (projectMapper.selectCount(Wrappers.<ProjectEntity>lambdaQuery().eq(ProjectEntity::getName, name)) > 0) {
                throw new BizException(ErrorCode.DUPLICATE_KEY, "项目名称已存在");
            }
            project.setName(name);
        }
        if (description != null) {
            project.setDescription(description);
        }
        projectMapper.updateById(project);
        return toVO(project, getMemberRoles(context.userId(), projectId));
    }

    /** 归档/激活项目（需 OWNER）。 */
    @Transactional
    public void archiveProject(Long projectId, boolean archived) {
        ProjectContext context = ProjectContextHolder.require();
        requireProjectOwner(context.userId(), projectId);
        ProjectEntity project = projectMapper.selectById(projectId);
        if (project == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "项目不存在");
        }
        project.setStatus(archived ? ProjectStatus.ARCHIVED : ProjectStatus.ACTIVE);
        projectMapper.updateById(project);
    }

    /** 查询项目成员列表。 */
    public List<com.kab.module.account.vo.ProjectMemberVO> listMembers(Long projectId) {
        ProjectContext context = ProjectContextHolder.require();
        ensureMember(context.userId(), projectId);
        List<ProjectMemberEntity> members = projectMemberMapper.selectList(
                Wrappers.<ProjectMemberEntity>lambdaQuery().eq(ProjectMemberEntity::getProjectId, projectId));
        return members.stream().map(this::toMemberVO).collect(Collectors.toList());
    }

    /** 添加/更新项目成员（需 OWNER/ADMIN）。 */
    @Transactional
    public com.kab.module.account.vo.ProjectMemberVO addOrUpdateMember(Long projectId, Long userId, ProjectRole role) {
        ProjectContext context = ProjectContextHolder.require();
        requireProjectAdmin(context.userId(), projectId);
        ProjectEntity project = projectMapper.selectById(projectId);
        if (project == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "项目不存在");
        }
        ProjectMemberEntity member = projectMemberMapper.selectOne(
                Wrappers.<ProjectMemberEntity>lambdaQuery()
                        .eq(ProjectMemberEntity::getProjectId, projectId)
                        .eq(ProjectMemberEntity::getUserId, userId));
        boolean isNew = false;
        if (member == null) {
            member = new ProjectMemberEntity();
            member.setProjectId(projectId);
            member.setUserId(userId);
            isNew = true;
        }
        member.setRole(role);
        member.setStatus(com.kab.common.enums.MemberStatus.ACTIVE);
        if (isNew) {
            projectMemberMapper.insert(member);
        } else {
            projectMemberMapper.updateById(member);
        }
        return toMemberVO(member);
    }

    /** 移除项目成员（需 OWNER/ADMIN；不可移除最后一个 OWNER）。 */
    @Transactional
    public void removeMember(Long projectId, Long userId) {
        ProjectContext context = ProjectContextHolder.require();
        requireProjectAdmin(context.userId(), projectId);
        // 不可移除自己如果是最后一个 OWNER
        ProjectMemberEntity target = projectMemberMapper.selectOne(
                Wrappers.<ProjectMemberEntity>lambdaQuery()
                        .eq(ProjectMemberEntity::getProjectId, projectId)
                        .eq(ProjectMemberEntity::getUserId, userId));
        if (target == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "成员不存在");
        }
        if (target.getRole() == ProjectRole.OWNER) {
            long ownerCount = projectMemberMapper.selectCount(
                    Wrappers.<ProjectMemberEntity>lambdaQuery()
                            .eq(ProjectMemberEntity::getProjectId, projectId)
                            .eq(ProjectMemberEntity::getRole, ProjectRole.OWNER)
                            .eq(ProjectMemberEntity::getStatus, com.kab.common.enums.MemberStatus.ACTIVE));
            if (ownerCount <= 1) {
                throw new BizException(ErrorCode.FORBIDDEN, "至少保留一个 OWNER");
            }
        }
        projectMemberMapper.deleteById(target.getId());
    }

    /** 切换当前项目上下文（重签令牌）。 */
    public com.kab.infra.security.service.AuthService.IssuedSession switchProject(Long projectId) {
        return authService.switchProject(projectId);
    }

    /* ==================== 内部方法 ==================== */

    private void ensureMember(Long userId, Long projectId) {
        boolean exists = projectMemberMapper.selectCount(
                Wrappers.<ProjectMemberEntity>lambdaQuery()
                        .eq(ProjectMemberEntity::getProjectId, projectId)
                        .eq(ProjectMemberEntity::getUserId, userId)
                        .eq(ProjectMemberEntity::getStatus, com.kab.common.enums.MemberStatus.ACTIVE)) > 0;
        if (!exists) {
            throw new BizException(ErrorCode.FORBIDDEN, "非项目成员");
        }
    }

    private void requireProjectAdmin(Long userId, Long projectId) {
        ProjectMemberEntity member = projectMemberMapper.selectOne(
                Wrappers.<ProjectMemberEntity>lambdaQuery()
                        .eq(ProjectMemberEntity::getProjectId, projectId)
                        .eq(ProjectMemberEntity::getUserId, userId));
        if (member == null || member.getStatus() != com.kab.common.enums.MemberStatus.ACTIVE
                || (member.getRole() != ProjectRole.OWNER && member.getRole() != ProjectRole.ADMIN)) {
            throw new BizException(ErrorCode.FORBIDDEN, "需要项目管理员权限");
        }
    }

    private void requireProjectOwner(Long userId, Long projectId) {
        ProjectMemberEntity member = projectMemberMapper.selectOne(
                Wrappers.<ProjectMemberEntity>lambdaQuery()
                        .eq(ProjectMemberEntity::getProjectId, projectId)
                        .eq(ProjectMemberEntity::getUserId, userId));
        if (member == null || member.getRole() != ProjectRole.OWNER) {
            throw new BizException(ErrorCode.FORBIDDEN, "需要项目 OWNER 权限");
        }
    }

    private Set<ProjectRole> getMemberRoles(Long userId, Long projectId) {
        ProjectMemberEntity member = projectMemberMapper.selectOne(
                Wrappers.<ProjectMemberEntity>lambdaQuery()
                        .eq(ProjectMemberEntity::getProjectId, projectId)
                        .eq(ProjectMemberEntity::getUserId, userId));
        return member == null ? Set.of() : Set.of(member.getRole());
    }

    private ProjectVO toVO(ProjectEntity p, Set<ProjectRole> roles) {
        return new ProjectVO(p.getId(), p.getName(), p.getDescription(), p.getStatus().name(), roles);
    }

    private com.kab.module.account.vo.ProjectMemberVO toMemberVO(ProjectMemberEntity m) {
        return new com.kab.module.account.vo.ProjectMemberVO(m.getId(), m.getProjectId(), m.getUserId(),
                m.getRole().name(), m.getStatus().name());
    }
}