package com.kab.infra.security;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.kab.common.enums.MemberStatus;
import com.kab.common.enums.ProjectRole;
import com.kab.common.enums.ProjectStatus;
import com.kab.common.enums.UserStatus;
import com.kab.config.SeedAdminProperties;
import com.kab.module.account.entity.ProjectEntity;
import com.kab.module.account.entity.ProjectMemberEntity;
import com.kab.module.account.entity.UserEntity;
import com.kab.module.account.mapper.ProjectMapper;
import com.kab.module.account.mapper.ProjectMemberMapper;
import com.kab.module.account.mapper.UserMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 种子管理员初始化。
 *
 * <p>设计依据：docs/design/04.API接口设计.md Q-API-4（已确认种子管理员账号：部署时通过 env
 * 配置超级管理员，代码层判定全局 {@code project:create} 权限，user 表不增加全局角色字段）。
 *
 * <p>行为：账号不存在时创建；若配置了项目名，则确保该项目存在并把管理员设为 OWNER。
 * 已存在的账号不会被覆盖（避免重置线上口令）。
 */
@Component
public class SeedAdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedAdminInitializer.class);

    private final SeedAdminProperties properties;
    private final UserMapper userMapper;
    private final ProjectMapper projectMapper;
    private final ProjectMemberMapper projectMemberMapper;
    private final PasswordEncoder passwordEncoder;

    public SeedAdminInitializer(SeedAdminProperties properties,
                                UserMapper userMapper,
                                ProjectMapper projectMapper,
                                ProjectMemberMapper projectMemberMapper,
                                PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.userMapper = userMapper;
        this.projectMapper = projectMapper;
        this.projectMemberMapper = projectMemberMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!properties.isEnabled()) {
            log.info("种子管理员初始化已关闭");
            return;
        }
        UserEntity user = userMapper.selectOne(Wrappers.<UserEntity>lambdaQuery()
                .eq(UserEntity::getUsername, properties.getUsername()));
        if (user == null) {
            UserEntity created = new UserEntity();
            created.setUsername(properties.getUsername());
            created.setEmail(properties.getEmail());
            created.setDisplayName(properties.getDisplayName());
            created.setPasswordHash(passwordEncoder.encode(properties.getPassword()));
            created.setStatus(UserStatus.ACTIVE);
            userMapper.insert(created);
            user = created;
            log.info("已创建种子管理员账号：{}", properties.getUsername());
        }
        String projectName = properties.getProjectName();
        if (projectName == null || projectName.isBlank()) {
            return;
        }
        ProjectEntity project = projectMapper.selectOne(Wrappers.<ProjectEntity>lambdaQuery()
                .eq(ProjectEntity::getName, projectName));
        if (project == null) {
            project = new ProjectEntity();
            project.setName(projectName);
            project.setDescription("初始化创建的项目");
            project.setStatus(ProjectStatus.ACTIVE);
            projectMapper.insert(project);
            log.info("已创建种子项目：{}", projectName);
        }
        ProjectMemberEntity member = projectMemberMapper.selectOne(Wrappers.<ProjectMemberEntity>lambdaQuery()
                .eq(ProjectMemberEntity::getProjectId, project.getId())
                .eq(ProjectMemberEntity::getUserId, user.getId()));
        if (member == null) {
            member = new ProjectMemberEntity();
            member.setProjectId(project.getId());
            member.setUserId(user.getId());
            member.setRole(ProjectRole.OWNER);
            member.setStatus(MemberStatus.ACTIVE);
            projectMemberMapper.insert(member);
            log.info("已授予种子管理员 {} 在项目 {} 中的 OWNER 角色", user.getUsername(), projectName);
        }
    }
}
