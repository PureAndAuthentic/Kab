package com.kab.infra.security.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.kab.common.context.ProjectContext;
import com.kab.common.context.ProjectContextHolder;
import com.kab.common.enums.ErrorCode;
import com.kab.common.enums.MemberStatus;
import com.kab.common.enums.ProjectRole;
import com.kab.common.enums.ProjectStatus;
import com.kab.common.enums.UserStatus;
import com.kab.common.exception.BizException;
import com.kab.config.JwtProperties;
import com.kab.config.SeedAdminProperties;
import com.kab.infra.cache.RedisKeys;
import com.kab.infra.security.JwtTokenProvider;
import com.kab.infra.security.dto.LoginRequest;
import com.kab.infra.security.vo.AuthTokenVO;
import com.kab.infra.security.vo.ProjectOptionVO;
import com.kab.infra.security.vo.UserInfoVO;
import com.kab.module.account.entity.ProjectEntity;
import com.kab.module.account.entity.ProjectMemberEntity;
import com.kab.module.account.entity.UserEntity;
import com.kab.module.account.mapper.ProjectMapper;
import com.kab.module.account.mapper.ProjectMemberMapper;
import com.kab.module.account.mapper.UserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 认证服务（I1 认证授权横切能力）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §2.1（JWT 携带项目上下文、切换项目重签令牌）、
 * §3.1（login / refresh / logout / switch-project / me 的行为与错误码）。
 *
 * <p>令牌生命周期：access 2h、refresh 7d；refresh 的 jti 登记在 Redis，
 * 注销时同时吊销 access（黑名单）与 refresh（删除登记），保证「注销后立即失效」。
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserMapper userMapper;
    private final ProjectMapper projectMapper;
    private final ProjectMemberMapper projectMemberMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final JwtProperties jwtProperties;
    private final SeedAdminProperties seedAdminProperties;
    private final StringRedisTemplate redisTemplate;

    public AuthService(UserMapper userMapper,
                       ProjectMapper projectMapper,
                       ProjectMemberMapper projectMemberMapper,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider jwtTokenProvider,
                       JwtProperties jwtProperties,
                       SeedAdminProperties seedAdminProperties,
                       StringRedisTemplate redisTemplate) {
        this.userMapper = userMapper;
        this.projectMapper = projectMapper;
        this.projectMemberMapper = projectMemberMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.jwtProperties = jwtProperties;
        this.seedAdminProperties = seedAdminProperties;
        this.redisTemplate = redisTemplate;
    }

    /**
     * 登录。
     *
     * @param request 登录请求
     * @return 认证结果
     */
    @Transactional
    public IssuedSession login(LoginRequest request) {
        UserEntity user = userMapper.selectOne(Wrappers.<UserEntity>lambdaQuery()
                .eq(UserEntity::getUsername, request.getUsername()));
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            // 不区分“用户不存在”与“密码错误”，避免账号枚举
            throw new BizException(ErrorCode.BAD_CREDENTIALS);
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BizException(ErrorCode.FORBIDDEN, "账号已被禁用");
        }
        user.setLastLoginAt(LocalDateTime.now(ZoneOffset.UTC));
        userMapper.updateById(user);

        List<ProjectOptionVO> projects = listProjects(user.getId());
        ProjectOptionVO current = projects.isEmpty() ? null : projects.get(0);
        return issue(user.getId(), current, projects);
    }

    /**
     * 刷新令牌（旋转式：旧 refresh 立即失效，签发新的一对）。
     *
     * @param refreshToken 请求体中的刷新令牌，可为空（改用 Cookie）
     * @return 认证结果
     */
    @Transactional
    public IssuedSession refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new BizException(ErrorCode.REFRESH_TOKEN_INVALID);
        }
        JwtTokenProvider.ParsedToken parsed = jwtTokenProvider.parse(refreshToken);
        if (parsed == null || !JwtTokenProvider.TYPE_REFRESH.equals(parsed.type())) {
            throw new BizException(ErrorCode.REFRESH_TOKEN_INVALID);
        }
        // refresh 的 jti 必须仍在 Redis 登记中（注销即删除）
        String registered = redisTemplate.opsForValue().get(RedisKeys.refreshToken(parsed.jti()));
        if (registered == null || !registered.equals(String.valueOf(parsed.userId()))) {
            throw new BizException(ErrorCode.REFRESH_TOKEN_INVALID);
        }
        UserEntity user = userMapper.selectById(parsed.userId());
        if (user == null || user.getStatus() != UserStatus.ACTIVE) {
            throw new BizException(ErrorCode.REFRESH_TOKEN_INVALID);
        }
        redisTemplate.delete(RedisKeys.refreshToken(parsed.jti()));

        List<ProjectOptionVO> projects = listProjects(user.getId());
        ProjectOptionVO current = projects.stream()
                .filter(p -> p.id().equals(parsed.projectId()))
                .findFirst()
                .orElse(projects.isEmpty() ? null : projects.get(0));
        return issue(user.getId(), current, projects);
    }

    /**
     * 注销：吊销当前 access 令牌并注销 refresh 令牌（幂等）。
     *
     * @param accessToken  当前访问令牌原始串，可为空
     * @param refreshToken 当前刷新令牌，可为空
     */
    public void logout(String accessToken, String refreshToken) {
        if (accessToken != null && !accessToken.isBlank()) {
            JwtTokenProvider.ParsedToken parsed = jwtTokenProvider.parse(accessToken);
            if (parsed != null && parsed.jti() != null) {
                // jti 黑名单 TTL 与令牌剩余有效期一致
                redisTemplate.opsForValue().set(RedisKeys.revokedJti(parsed.jti()), "1", remainingTtl(parsed));
            }
        }
        if (refreshToken != null && !refreshToken.isBlank()) {
            JwtTokenProvider.ParsedToken parsed = jwtTokenProvider.parse(refreshToken);
            if (parsed != null && parsed.jti() != null) {
                redisTemplate.delete(RedisKeys.refreshToken(parsed.jti()));
            }
        }
    }

    /**
     * 切换项目上下文：校验成员有效性后重签令牌。
     *
     * @param projectId 目标项目 ID
     * @return 认证结果
     */
    @Transactional
    public IssuedSession switchProject(Long projectId) {
        ProjectContext context = ProjectContextHolder.require();
        UserEntity user = userMapper.selectById(context.userId());
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        List<ProjectOptionVO> projects = listProjects(user.getId());
        ProjectOptionVO target = projects.stream()
                .filter(p -> p.id().equals(projectId))
                .findFirst()
                .orElseThrow(() -> new BizException(ErrorCode.NOT_PROJECT_MEMBER));
        return issue(user.getId(), target, projects);
    }

    /**
     * 当前用户信息。
     *
     * @return 用户信息（含所属项目与角色）
     */
    public UserInfoVO me() {
        ProjectContext context = ProjectContextHolder.require();
        UserEntity user = userMapper.selectById(context.userId());
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return toUserInfo(user, listProjects(user.getId()));
    }

    /* ==================== 内部方法 ==================== */

    private IssuedSession issue(Long userId, ProjectOptionVO current, List<ProjectOptionVO> projects) {
        Set<ProjectRole> roles = current == null || current.role() == null
                ? Set.of()
                : Set.of(ProjectRole.valueOf(current.role()));
        Long projectId = current == null ? null : current.id();

        JwtTokenProvider.IssuedToken access = jwtTokenProvider.issueAccessToken(userId, projectId, roles);
        JwtTokenProvider.IssuedToken refresh = jwtTokenProvider.issueRefreshToken(userId, projectId, roles);

        // 登记 refresh 的 jti，注销时据此失效
        redisTemplate.opsForValue().set(RedisKeys.refreshToken(refresh.jti()), String.valueOf(userId),
                jwtProperties.getRefreshTtl());

        UserEntity user = userMapper.selectById(userId);
        return new IssuedSession(access.token(), refresh.token(), toUserInfo(user, projects));
    }

    /**
     * 签发会话（内部结构）。
     *
     * <p>刷新令牌在此始终携带，由 Controller 决定写入 Cookie 还是（可选）响应体。
     *
     * @param accessToken  访问令牌
     * @param refreshToken 刷新令牌
     * @param user         用户信息
     */
    public record IssuedSession(String accessToken, String refreshToken, UserInfoVO user) {
    }

    private UserInfoVO toUserInfo(UserEntity user, List<ProjectOptionVO> projects) {
        return new UserInfoVO(user.getId(), user.getUsername(), user.getDisplayName(), user.getEmail(), projects);
    }

    /** 查询用户所属的有效项目（成员 ACTIVE 且项目 ACTIVE）。 */
    private List<ProjectOptionVO> listProjects(Long userId) {
        List<ProjectMemberEntity> members = projectMemberMapper.selectList(
                Wrappers.<ProjectMemberEntity>lambdaQuery()
                        .eq(ProjectMemberEntity::getUserId, userId)
                        .eq(ProjectMemberEntity::getStatus, MemberStatus.ACTIVE));
        if (members.isEmpty()) {
            return List.of();
        }
        List<Long> projectIds = members.stream().map(ProjectMemberEntity::getProjectId).toList();
        Map<Long, ProjectEntity> projectMap = projectMapper.selectBatchIds(projectIds).stream()
                .filter(p -> p.getStatus() == ProjectStatus.ACTIVE)
                .collect(Collectors.toMap(ProjectEntity::getId, Function.identity()));
        return members.stream()
                .filter(m -> projectMap.containsKey(m.getProjectId()))
                .map(m -> new ProjectOptionVO(m.getProjectId(), projectMap.get(m.getProjectId()).getName(),
                        m.getRole().name()))
                .toList();
    }

    private Duration remainingTtl(JwtTokenProvider.ParsedToken parsed) {
        if (parsed == null || parsed.expiresAt() == null) {
            return Duration.ofMinutes(5);
        }
        Duration ttl = Duration.between(java.time.Instant.now(), parsed.expiresAt().toInstant());
        return ttl.isNegative() ? Duration.ofSeconds(1) : ttl;
    }

    /** 是否为种子管理员（拥有全局 project:create 权限，Q-API-4）。 */
    public boolean isSeedAdmin(Long userId) {
        if (!seedAdminProperties.isEnabled() || userId == null) {
            return false;
        }
        UserEntity user = userMapper.selectById(userId);
        return user != null && seedAdminProperties.getUsername().equals(user.getUsername());
    }
}
