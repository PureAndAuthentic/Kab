-- ==========================================================================
-- Flyway 迁移脚本 V1 · 基线建表
--
-- 本文件是 scripts/sql/schema.sql 的 Flyway 落地副本，二者内容必须保持一致
-- （schema.sql 为评审与交付口径，03.数据库设计.md 为设计口径）。
--
-- 规则：
--   1. V1 一经在任何环境执行即不可修改（Flyway 校验 checksum）；
--   2. 后续所有结构变更一律新增 V2、V3…… 增量脚本；
--   3. 规范：docs/rules/database-rules.md
--      · 无物理外键，逻辑关联由应用层维护
--      · 审计字段 created_at / updated_at / created_by / updated_by
--      · 自增主键 id；时间 DATETIME（UTC 存储）
-- ==========================================================================

-- ==========================================================================
-- Kab 具身智能数据标注平台 · 数据库建表脚本
-- 版本：v1.0 | 日期：2026-12-11
-- 规范：docs/rules/database-rules.md
-- 设计：docs/design/03.数据库设计.md
--
-- 约定：
--   - 存储引擎：InnoDB
--   - 字符集：utf8mb4 / utf8mb4_unicode_ci
--   - 时间：DATETIME（UTC 存储）
--   - 主键：自增 BIGINT id
--   - 无物理外键（逻辑关联，应用层维护完整性）
--   - 审计字段：created_at / updated_at / created_by / updated_by
-- ==========================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ========================================================================
-- I2 · 账号成员模块
-- ========================================================================

-- ------------------------------------------------------------------------
-- user · 用户表
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `user` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT,
    `username`      VARCHAR(64)  NOT NULL                COMMENT '登录名',
    `email`         VARCHAR(128) NOT NULL                COMMENT '邮箱',
    `password_hash` VARCHAR(255) NOT NULL                COMMENT 'BCrypt 哈希',
    `display_name`  VARCHAR(64)  NOT NULL                COMMENT '显示名',
    `avatar_url`    VARCHAR(512) NULL                    COMMENT '头像 URL',
    `status`        VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE / DISABLED',
    `last_login_at` DATETIME     NULL                    COMMENT '最后登录时间',
    `created_at`    DATETIME     NOT NULL,
    `updated_at`    DATETIME     NOT NULL,
    `created_by`    BIGINT       NULL,
    `updated_by`    BIGINT       NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`),
    UNIQUE KEY `uk_email`    (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';

-- ------------------------------------------------------------------------
-- project · 项目表
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `project` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT,
    `name`        VARCHAR(128) NOT NULL                COMMENT '项目名称',
    `description` VARCHAR(512) NULL                    COMMENT '描述',
    `status`      VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE / ARCHIVED',
    `created_at`  DATETIME     NOT NULL,
    `updated_at`  DATETIME     NOT NULL,
    `created_by`  BIGINT       NULL,
    `updated_by`  BIGINT       NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='项目表';

-- ------------------------------------------------------------------------
-- project_member · 项目成员表
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `project_member` (
    `id`         BIGINT      NOT NULL AUTO_INCREMENT,
    `project_id` BIGINT      NOT NULL                 COMMENT '所属项目',
    `user_id`    BIGINT      NOT NULL                 COMMENT '用户 ID',
    `role`       VARCHAR(32) NOT NULL                 COMMENT 'OWNER/ADMIN/ANNOTATOR/REVIEWER/QC_INSPECTOR',
    `status`     VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE / DISABLED',
    `created_at` DATETIME    NOT NULL,
    `updated_at` DATETIME    NOT NULL,
    `created_by` BIGINT      NULL,
    `updated_by` BIGINT      NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_project_user` (`project_id`, `user_id`),
    KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='项目成员表';

-- ========================================================================
-- M1 · 模板标签模块
-- ========================================================================

-- ------------------------------------------------------------------------
-- category · 标签树
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `category` (
    `id`         BIGINT      NOT NULL AUTO_INCREMENT,
    `project_id` BIGINT      NOT NULL                 COMMENT '项目隔离',
    `parent_id`  BIGINT      NULL                     COMMENT '父标签 ID，NULL=根',
    `name`       VARCHAR(64) NOT NULL                 COMMENT '标签名',
    `color`      VARCHAR(16) NULL                     COMMENT '颜色 #hex',
    `sort_order` INT         NOT NULL DEFAULT 0       COMMENT '排序',
    `is_deleted` TINYINT(1)  NOT NULL DEFAULT 0       COMMENT '软删除',
    `created_at` DATETIME    NOT NULL,
    `updated_at` DATETIME    NOT NULL,
    `created_by` BIGINT      NULL,
    `updated_by` BIGINT      NULL,
    PRIMARY KEY (`id`),
    KEY `idx_project_parent` (`project_id`, `parent_id`),
    KEY `idx_project_name`   (`project_id`, `name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='标签树';

-- ------------------------------------------------------------------------
-- template · 模板（逻辑实体）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `template` (
    `id`                 BIGINT       NOT NULL AUTO_INCREMENT,
    `project_id`         BIGINT       NOT NULL,
    `name`               VARCHAR(128) NOT NULL         COMMENT '模板名',
    `description`        VARCHAR(512) NULL,
    `current_version_id` BIGINT       NULL             COMMENT '当前版本 ID',
    `status`             VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE / ARCHIVED',
    `created_at`         DATETIME     NOT NULL,
    `updated_at`         DATETIME     NOT NULL,
    `created_by`         BIGINT       NULL,
    `updated_by`         BIGINT       NULL,
    PRIMARY KEY (`id`),
    KEY `idx_project_id` (`project_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='模板';

-- ------------------------------------------------------------------------
-- template_version · 模板版本（不可变）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `template_version` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT,
    `template_id`  BIGINT       NOT NULL               COMMENT '所属模板',
    `version_no`   VARCHAR(32)  NOT NULL               COMMENT '版本号 v1/v2',
    `status`       VARCHAR(16)  NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / PUBLISHED / ARCHIVED',
    `field_schema` JSON         NULL                   COMMENT '字段定义快照',
    `category_ids` JSON         NULL                   COMMENT '引用标签 ID 集合',
    `published_at` DATETIME     NULL,
    `published_by` BIGINT       NULL,
    `created_at`   DATETIME     NOT NULL,
    `updated_at`   DATETIME     NOT NULL,
    `created_by`   BIGINT       NULL,
    `updated_by`   BIGINT       NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_template_version` (`template_id`, `version_no`),
    KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='模板版本（不可变）';

-- ------------------------------------------------------------------------
-- template_field · 模板字段定义
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `template_field` (
    `id`                  BIGINT       NOT NULL AUTO_INCREMENT,
    `template_version_id` BIGINT       NOT NULL         COMMENT '所属版本',
    `field_key`           VARCHAR(64)  NOT NULL         COMMENT '字段键名',
    `field_label`         VARCHAR(128) NOT NULL         COMMENT '显示名',
    `field_type`          VARCHAR(16)  NOT NULL         COMMENT 'ENUM/BOOLEAN/NUMBER/TEXT/MULTI',
    `is_required`         TINYINT(1)   NOT NULL DEFAULT 0,
    `validation_rule`     JSON         NULL             COMMENT '校验规则',
    `options`             JSON         NULL             COMMENT '枚举/多选选项',
    `sort_order`          INT          NOT NULL DEFAULT 0,
    `created_at`          DATETIME     NOT NULL,
    `updated_at`          DATETIME     NOT NULL,
    `created_by`          BIGINT       NULL,
    `updated_by`          BIGINT       NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_version_field` (`template_version_id`, `field_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='模板字段定义';

-- ========================================================================
-- M2 · 数据集模块
-- ========================================================================

-- ------------------------------------------------------------------------
-- dataset · 数据集
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `dataset` (
    `id`                  BIGINT       NOT NULL AUTO_INCREMENT,
    `project_id`          BIGINT       NOT NULL,
    `name`                VARCHAR(128) NOT NULL,
    `description`         VARCHAR(512) NULL,
    `template_version_id` BIGINT       NOT NULL         COMMENT '绑定模板版本',
    `status`              VARCHAR(16)  NOT NULL DEFAULT 'CREATING' COMMENT 'CREATING/IMPORTING/READY/ARCHIVED',
    `episode_count`       INT          NOT NULL DEFAULT 0,
    `frame_count`         INT          NOT NULL DEFAULT 0,
    `split_config`        JSON         NULL             COMMENT '切分配置',
    `created_at`          DATETIME     NOT NULL,
    `updated_at`          DATETIME     NOT NULL,
    `created_by`          BIGINT       NULL,
    `updated_by`          BIGINT       NULL,
    PRIMARY KEY (`id`),
    KEY `idx_project_status` (`project_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='数据集';

-- ------------------------------------------------------------------------
-- scene_group · 场景组（决策 19：按 scene_id 分组防泄漏）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `scene_group` (
    `id`            BIGINT      NOT NULL AUTO_INCREMENT,
    `dataset_id`    BIGINT      NOT NULL,
    `project_id`    BIGINT      NOT NULL,
    `scene_id`      VARCHAR(64) NOT NULL               COMMENT '场景标识',
    `episode_count` INT         NOT NULL DEFAULT 0,
    `created_at`    DATETIME    NOT NULL,
    `updated_at`    DATETIME    NOT NULL,
    `created_by`    BIGINT      NULL,
    `updated_by`    BIGINT      NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_dataset_scene` (`dataset_id`, `scene_id`),
    KEY `idx_project_id` (`project_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='场景组';

-- ------------------------------------------------------------------------
-- episode · 数据片段（核心业务单元）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `episode` (
    `id`                  BIGINT        NOT NULL AUTO_INCREMENT,
    `dataset_id`          BIGINT        NOT NULL,
    `project_id`          BIGINT        NOT NULL,
    `scene_id`            VARCHAR(64)   NULL             COMMENT '所属场景',
    `template_version_id` BIGINT        NOT NULL         COMMENT '绑定模板版本',
    `calibration_id`      BIGINT        NULL             COMMENT '当前标定版本',
    `external_id`         VARCHAR(128)  NULL             COMMENT '外部标识（manifest）',
    `frame_count`         INT           NOT NULL DEFAULT 0,
    `channel_count`       INT           NOT NULL DEFAULT 0,
    `duration_sec`        DECIMAL(10,2) NULL,
    `status`              VARCHAR(16)   NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/READY/FAILED',
    `created_at`          DATETIME      NOT NULL,
    `updated_at`          DATETIME      NOT NULL,
    `created_by`          BIGINT        NULL,
    `updated_by`          BIGINT        NULL,
    PRIMARY KEY (`id`),
    KEY `idx_dataset_status`  (`dataset_id`, `status`),
    KEY `idx_project_scene`   (`project_id`, `scene_id`),
    KEY `idx_external`        (`external_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='数据片段（Episode）';

-- ------------------------------------------------------------------------
-- channel · 数据通道
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `channel` (
    `id`               BIGINT        NOT NULL AUTO_INCREMENT,
    `episode_id`       BIGINT        NOT NULL,
    `project_id`       BIGINT        NOT NULL,
    `channel_type`     VARCHAR(16)   NOT NULL            COMMENT 'CAMERA/LIDAR/IMU/RADAR',
    `channel_name`     VARCHAR(128)  NOT NULL            COMMENT '通道名',
    `codec`            VARCHAR(32)   NULL                COMMENT '编码格式',
    `width`            INT           NULL                COMMENT '宽（像素）',
    `height`           INT           NULL                COMMENT '高（像素）',
    `fps`              DECIMAL(8,2)  NULL                COMMENT '帧率',
    `frame_count`      INT           NOT NULL DEFAULT 0,
    `storage_path`     VARCHAR(512)  NULL                COMMENT 'MinIO 路径',
    `coordinate_frame` VARCHAR(64)   NULL                COMMENT '坐标系定义',
    `created_at`       DATETIME      NOT NULL,
    `updated_at`       DATETIME      NOT NULL,
    `created_by`       BIGINT        NULL,
    `updated_by`       BIGINT        NULL,
    PRIMARY KEY (`id`),
    KEY `idx_episode_id` (`episode_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='数据通道';

-- ------------------------------------------------------------------------
-- calibration · 标定（版本化）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `calibration` (
    `id`               BIGINT        NOT NULL AUTO_INCREMENT,
    `dataset_id`       BIGINT        NOT NULL,
    `project_id`       BIGINT        NOT NULL,
    `version_no`       VARCHAR(32)   NOT NULL            COMMENT '标定版本号',
    `source_episode_id` BIGINT       NULL                COMMENT '来源 Episode',
    `extrinsic_matrix` JSON          NULL                COMMENT '外参矩阵（4×4）',
    `time_offset_sec`  DECIMAL(10,6) NULL                COMMENT '时间偏移（秒）',
    `target_frame`     VARCHAR(64)   NULL                COMMENT '目标坐标系',
    `status`           VARCHAR(16)   NOT NULL DEFAULT 'VALID' COMMENT 'VALID / DEPRECATED',
    `created_at`       DATETIME      NOT NULL,
    `updated_at`       DATETIME      NOT NULL,
    `created_by`       BIGINT        NULL,
    `updated_by`       BIGINT        NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_dataset_calib` (`dataset_id`, `version_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='标定（版本化）';

-- ------------------------------------------------------------------------
-- frame_map · 时间轴映射（决策 3 / DB-2：关系表 + 复合索引）
-- 百万帧级大表，无 updated_at/created_by（导入管道批量写入）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `frame_map` (
    `id`                  BIGINT  NOT NULL AUTO_INCREMENT,
    `episode_id`          BIGINT  NOT NULL,
    `channel_id`          BIGINT  NOT NULL,
    `frame_index`         INT     NOT NULL              COMMENT '全局帧索引（唯一权威）',
    `timestamp_us`        BIGINT  NOT NULL              COMMENT '时间戳（微秒）',
    `channel_frame_index` INT     NOT NULL              COMMENT '通道内帧序号',
    `created_at`          DATETIME NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_ep_ch_frame`    (`episode_id`, `channel_id`, `frame_index`),
    KEY `idx_episode_frame`        (`episode_id`, `frame_index`),
    KEY `idx_channel_ts`           (`channel_id`, `timestamp_us`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='时间轴映射';

-- ------------------------------------------------------------------------
-- split · 切分（决策 19）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `split` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT,
    `dataset_id`    BIGINT       NOT NULL,
    `project_id`    BIGINT       NOT NULL,
    `split_name`    VARCHAR(16)  NOT NULL               COMMENT 'TRAIN / VAL / TEST',
    `split_type`    VARCHAR(16)  NOT NULL DEFAULT 'RATIO' COMMENT 'RATIO / MANUAL',
    `ratio`         DECIMAL(5,2) NULL                   COMMENT '比例 0.00-1.00',
    `episode_count` INT          NOT NULL DEFAULT 0,
    `created_at`    DATETIME     NOT NULL,
    `updated_at`    DATETIME     NOT NULL,
    `created_by`    BIGINT       NULL,
    `updated_by`    BIGINT       NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_dataset_split` (`dataset_id`, `split_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='切分';

-- ------------------------------------------------------------------------
-- split_episode · 切分-Episode 关联
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `split_episode` (
    `id`         BIGINT   NOT NULL AUTO_INCREMENT,
    `split_id`   BIGINT   NOT NULL,
    `episode_id` BIGINT   NOT NULL,
    `created_at` DATETIME NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_split_episode` (`split_id`, `episode_id`),
    KEY `idx_episode_id` (`episode_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='切分-Episode 关联';

-- ========================================================================
-- M3 · 导入管道模块
-- ========================================================================

-- ------------------------------------------------------------------------
-- import_task · 导入任务
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `import_task` (
    `id`                    BIGINT      NOT NULL AUTO_INCREMENT,
    `dataset_id`            BIGINT      NOT NULL,
    `project_id`            BIGINT      NOT NULL,
    `asset_id`              BIGINT      NULL,
    `status`                VARCHAR(32) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/MANIFEST_CHECK/CALIBRATION/ALIGNMENT/POINTCLOUD_CONVERT/METADATA_WRITE/SPLIT_ASSIGN/DONE/FAILED/PARTIAL_FAILED',
    `progress`              INT         NOT NULL DEFAULT 0 COMMENT '进度 0-100',
    `total_episodes`        INT         NOT NULL DEFAULT 0,
    `processed_episodes`    INT         NOT NULL DEFAULT 0,
    `error_log`             TEXT        NULL,
    `started_at`            DATETIME    NULL,
    `finished_at`           DATETIME    NULL,
    `created_at`            DATETIME    NOT NULL,
    `updated_at`            DATETIME    NOT NULL,
    `created_by`            BIGINT      NULL,
    `updated_by`            BIGINT      NULL,
    PRIMARY KEY (`id`),
    KEY `idx_dataset_status` (`dataset_id`, `status`),
    KEY `idx_asset_id`       (`asset_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='导入任务';

-- ------------------------------------------------------------------------
-- asset · 资产登记（决策 7：预签名上传后登记）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `asset` (
    `id`             BIGINT       NOT NULL AUTO_INCREMENT,
    `project_id`     BIGINT       NOT NULL,
    `dataset_id`     BIGINT       NULL,
    `import_task_id` BIGINT       NULL,
    `file_name`      VARCHAR(255) NOT NULL,
    `file_size`      BIGINT       NOT NULL DEFAULT 0    COMMENT '字节',
    `storage_path`   VARCHAR(512) NOT NULL               COMMENT 'MinIO 路径',
    `etag`           VARCHAR(128) NULL,
    `upload_status`  VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/UPLOADING/DONE/FAILED',
    `created_at`     DATETIME     NOT NULL,
    `updated_at`     DATETIME     NOT NULL,
    `created_by`     BIGINT       NULL,
    `updated_by`     BIGINT       NULL,
    PRIMARY KEY (`id`),
    KEY `idx_project_id`    (`project_id`),
    KEY `idx_import_task`   (`import_task_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='资产登记';

-- ========================================================================
-- M4 · 任务分发模块
-- ========================================================================

-- ------------------------------------------------------------------------
-- task · 任务（决策 13/决策 D3/D4：游标分页 + 租约回收）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `task` (
    `id`                 BIGINT      NOT NULL AUTO_INCREMENT,
    `dataset_id`         BIGINT      NOT NULL,
    `episode_id`         BIGINT      NOT NULL,
    `project_id`         BIGINT      NOT NULL,
    `template_version_id` BIGINT     NOT NULL,
    `assignee_id`        BIGINT      NULL                COMMENT '当前标注员',
    `status`             VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/IN_PROGRESS/REVIEWING/QC_PENDING/QC_IN_PROGRESS/DELIVERED/REWORK',
    `priority`           VARCHAR(4)  NOT NULL DEFAULT 'P1' COMMENT 'P0/P1/P2',
    `waiting_since`      DATETIME    NOT NULL             COMMENT '进入当前状态时间',
    `lease_owner`        BIGINT      NULL                COMMENT '租约持有者',
    `lease_expire_at`    DATETIME    NULL                COMMENT '租约到期',
    `reclaim_count`      INT         NOT NULL DEFAULT 0  COMMENT '回收次数',
    `is_high_difficulty` TINYINT(1)  NOT NULL DEFAULT 0  COMMENT '高难度标记',
    `submitter_id`       BIGINT      NULL,
    `submit_at`          DATETIME    NULL,
    `reviewer_id`        BIGINT      NULL,
    `review_at`          DATETIME    NULL,
    `qc_inspector_id`    BIGINT      NULL,
    `qc_at`              DATETIME    NULL,
    `created_at`         DATETIME    NOT NULL,
    `updated_at`         DATETIME    NOT NULL,
    `created_by`         BIGINT      NULL,
    `updated_by`         BIGINT      NULL,
    PRIMARY KEY (`id`),
    KEY `idx_pool_cursor`  (`project_id`, `status`, `priority` DESC, `waiting_since` ASC, `id`),
    KEY `idx_assignee`     (`assignee_id`, `status`),
    KEY `idx_lease_expire` (`lease_expire_at`),
    KEY `idx_episode`      (`episode_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='任务';

-- ------------------------------------------------------------------------
-- task_exclusion · 任务排除（决策 D4：放弃 2 次后不可见）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `task_exclusion` (
    `id`            BIGINT   NOT NULL AUTO_INCREMENT,
    `task_id`       BIGINT   NOT NULL,
    `user_id`       BIGINT   NOT NULL,
    `exclude_count` INT      NOT NULL DEFAULT 1,
    `created_at`    DATETIME NOT NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_task_user` (`task_id`, `user_id`),
    KEY `idx_user_id` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='任务排除';

-- ========================================================================
-- M5 · 标注核心模块
-- ========================================================================

-- ------------------------------------------------------------------------
-- annotation · 标注结果（canonical 中间模型）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `annotation` (
    `id`                  BIGINT      NOT NULL AUTO_INCREMENT,
    `task_id`             BIGINT      NOT NULL,
    `episode_id`          BIGINT      NOT NULL,
    `project_id`          BIGINT      NOT NULL,
    `template_version_id` BIGINT      NOT NULL,
    `frame_index`         INT         NULL               COMMENT '帧索引，NULL=全 Episode',
    `annotation_json`     JSON        NOT NULL            COMMENT 'canonical 中间模型',
    `object_count`        INT         NOT NULL DEFAULT 0,
    `track_count`         INT         NOT NULL DEFAULT 0,
    `status`              VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/SUBMITTED/APPROVED/REJECTED',
    `created_at`          DATETIME    NOT NULL,
    `updated_at`          DATETIME    NOT NULL,
    `created_by`          BIGINT      NULL,
    `updated_by`          BIGINT      NULL,
    PRIMARY KEY (`id`),
    KEY `idx_task_id`         (`task_id`),
    KEY `idx_episode_frame`   (`episode_id`, `frame_index`),
    KEY `idx_project_status`  (`project_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='标注结果';

-- ------------------------------------------------------------------------
-- annotation_history · 标注历史（全量快照，决策 10/24 / DB-1）
-- 按月 RANGE 分区，主键含分区键 created_at
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `annotation_history` (
    `id`                  BIGINT      NOT NULL AUTO_INCREMENT,
    `annotation_id`       BIGINT      NOT NULL,
    `task_id`             BIGINT      NOT NULL,
    `episode_id`          BIGINT      NOT NULL,
    `project_id`          BIGINT      NOT NULL,
    `action_type`         VARCHAR(16) NOT NULL            COMMENT 'CREATE/DRAFT/SUBMIT/APPROVE/REJECT/QC_PASS/QC_FAIL',
    `snapshot_json`       JSON        NOT NULL            COMMENT '全量快照',
    `operator_id`         BIGINT      NOT NULL,
    `template_version_id` BIGINT      NULL,
    `created_at`          DATETIME    NOT NULL             COMMENT '分区键',
    PRIMARY KEY (`id`, `created_at`),
    KEY `idx_annotation`   (`annotation_id`, `created_at` DESC),
    KEY `idx_task_action`  (`task_id`, `action_type`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='标注历史（全量快照，按月分区）'
PARTITION BY RANGE (TO_DAYS(`created_at`)) (
    PARTITION p202601 VALUES LESS THAN (TO_DAYS('2026-02-01')),
    PARTITION p202602 VALUES LESS THAN (TO_DAYS('2026-03-01')),
    PARTITION p202603 VALUES LESS THAN (TO_DAYS('2026-04-01')),
    PARTITION p202604 VALUES LESS THAN (TO_DAYS('2026-05-01')),
    PARTITION p202605 VALUES LESS THAN (TO_DAYS('2026-06-01')),
    PARTITION p202606 VALUES LESS THAN (TO_DAYS('2026-07-01')),
    PARTITION p202607 VALUES LESS THAN (TO_DAYS('2026-08-01')),
    PARTITION p202608 VALUES LESS THAN (TO_DAYS('2026-09-01')),
    PARTITION p202609 VALUES LESS THAN (TO_DAYS('2026-10-01')),
    PARTITION p202610 VALUES LESS THAN (TO_DAYS('2026-11-01')),
    PARTITION p202611 VALUES LESS THAN (TO_DAYS('2026-12-01')),
    PARTITION p202612 VALUES LESS THAN (TO_DAYS('2027-01-01')),
    PARTITION pmax      VALUES LESS THAN MAXVALUE
);

-- ------------------------------------------------------------------------
-- annotation_draft · 标注草稿（决策 14：断点续标）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `annotation_draft` (
    `id`           BIGINT   NOT NULL AUTO_INCREMENT,
    `annotation_id` BIGINT  NULL                    COMMENT '关联标注，首次草稿为 NULL',
    `task_id`      BIGINT   NOT NULL,
    `episode_id`   BIGINT   NOT NULL,
    `project_id`   BIGINT   NOT NULL,
    `draft_json`   JSON     NOT NULL,
    `created_at`   DATETIME NOT NULL,
    `updated_at`   DATETIME NOT NULL,
    `created_by`   BIGINT   NULL,
    `updated_by`   BIGINT   NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_task_episode` (`task_id`, `episode_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='标注草稿';

-- ========================================================================
-- M6 · 审核质检模块
-- ========================================================================

-- ------------------------------------------------------------------------
-- review_record · 审核记录
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `review_record` (
    `id`            BIGINT      NOT NULL AUTO_INCREMENT,
    `task_id`       BIGINT      NOT NULL,
    `project_id`    BIGINT      NOT NULL,
    `reviewer_id`   BIGINT      NOT NULL,
    `action`        VARCHAR(16) NOT NULL               COMMENT 'APPROVE / REJECT',
    `reject_reason` TEXT        NULL                   COMMENT '驳回原因（REJECT 必填）',
    `reviewed_at`   DATETIME    NOT NULL,
    `created_at`    DATETIME    NOT NULL,
    `updated_at`    DATETIME    NOT NULL,
    `created_by`    BIGINT      NULL,
    `updated_by`    BIGINT      NULL,
    PRIMARY KEY (`id`),
    KEY `idx_task_id`  (`task_id`),
    KEY `idx_reviewer` (`reviewer_id`, `reviewed_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='审核记录';

-- ------------------------------------------------------------------------
-- qc_record · 质检记录
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `qc_record` (
    `id`              BIGINT       NOT NULL AUTO_INCREMENT,
    `task_id`         BIGINT       NOT NULL,
    `project_id`      BIGINT       NOT NULL,
    `qc_inspector_id` BIGINT       NOT NULL,
    `is_qualified`    TINYINT(1)   NOT NULL             COMMENT '是否合格',
    `total_score`     DECIMAL(5,1) NOT NULL,
    `sampled_at`      DATETIME     NOT NULL,
    `created_at`      DATETIME     NOT NULL,
    `updated_at`      DATETIME     NOT NULL,
    `created_by`      BIGINT       NULL,
    `updated_by`      BIGINT       NULL,
    PRIMARY KEY (`id`),
    KEY `idx_task_id`   (`task_id`),
    KEY `idx_inspector` (`qc_inspector_id`, `sampled_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='质检记录';

-- ------------------------------------------------------------------------
-- qc_item · 质检扣分明细（9 类枚举）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `qc_item` (
    `id`             BIGINT       NOT NULL AUTO_INCREMENT,
    `qc_record_id`   BIGINT       NOT NULL,
    `deduction_type` VARCHAR(32)  NOT NULL              COMMENT '9 类扣分项枚举',
    `score`          DECIMAL(5,1) NOT NULL              COMMENT '扣分值（负数）',
    `description`    VARCHAR(512) NULL,
    `created_at`     DATETIME     NOT NULL,
    `updated_at`     DATETIME     NOT NULL,
    `created_by`     BIGINT       NULL,
    `updated_by`     BIGINT       NULL,
    PRIMARY KEY (`id`),
    KEY `idx_qc_record` (`qc_record_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='质检扣分明细';

-- ------------------------------------------------------------------------
-- performance · 标注员绩效（DB-4：MySQL 权威 + Redis 缓存）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `performance` (
    `id`              BIGINT       NOT NULL AUTO_INCREMENT,
    `user_id`         BIGINT       NOT NULL,
    `project_id`      BIGINT       NOT NULL,
    `total_tasks`     INT          NOT NULL DEFAULT 0,
    `qualified_tasks` INT          NOT NULL DEFAULT 0,
    `unqualified_tasks` INT        NOT NULL DEFAULT 0,
    `avg_score`       DECIMAL(5,1) NOT NULL DEFAULT 0,
    `last_updated_at` DATETIME     NOT NULL,
    `created_at`      DATETIME     NOT NULL,
    `updated_at`      DATETIME     NOT NULL,
    `created_by`      BIGINT       NULL,
    `updated_by`      BIGINT       NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_project` (`user_id`, `project_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='标注员绩效';

-- ========================================================================
-- M7 · 导出下载模块
-- ========================================================================

-- ------------------------------------------------------------------------
-- export_task · 导出任务（决策 21：异步导出）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `export_task` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT,
    `project_id`    BIGINT       NOT NULL,
    `task_name`     VARCHAR(128) NOT NULL,
    `export_format` VARCHAR(32)  NOT NULL               COMMENT 'COCO/JSONL/3D/KITTI/NUSCENES/TRAJECTORY/FUSION',
    `query_params`  JSON         NOT NULL               COMMENT '参数快照',
    `status`        VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/PROCESSING/DONE/FAILED/EXPIRED',
    `created_at`    DATETIME     NOT NULL,
    `updated_at`    DATETIME     NOT NULL,
    `created_by`    BIGINT       NULL,
    `updated_by`    BIGINT       NULL,
    PRIMARY KEY (`id`),
    KEY `idx_project_status` (`project_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='导出任务';

-- ------------------------------------------------------------------------
-- export_artifact · 导出产物
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `export_artifact` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT,
    `export_task_id` BIGINT      NOT NULL,
    `project_id`    BIGINT       NOT NULL,
    `file_name`     VARCHAR(255) NOT NULL,
    `file_size`     BIGINT       NOT NULL DEFAULT 0,
    `storage_path`  VARCHAR(512) NOT NULL,
    `format`        VARCHAR(32)  NOT NULL,
    `expire_at`     DATETIME     NULL,
    `created_at`    DATETIME     NOT NULL,
    `updated_at`    DATETIME     NOT NULL,
    `created_by`    BIGINT       NULL,
    `updated_by`    BIGINT       NULL,
    PRIMARY KEY (`id`),
    KEY `idx_export_task` (`export_task_id`),
    KEY `idx_expire`      (`expire_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='导出产物';

-- ------------------------------------------------------------------------
-- export_share · 导出分享链接（Q-API-2 确认新增）
-- 一个产物仅支持一个有效分享链接，重复分享覆盖旧链接
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `export_share` (
    `id`              BIGINT       NOT NULL AUTO_INCREMENT,
    `artifact_id`     BIGINT       NOT NULL                 COMMENT '所属导出产物',
    `project_id`      BIGINT       NOT NULL                 COMMENT '项目隔离',
    `password_hash`   VARCHAR(255) NOT NULL                 COMMENT '分享密码 BCrypt 哈希',
    `expire_at`       DATETIME     NOT NULL                 COMMENT '分享链接过期时间（≤7d）',
    `created_at`      DATETIME     NOT NULL,
    `updated_at`      DATETIME     NOT NULL,
    `created_by`      BIGINT       NULL,
    `updated_by`      BIGINT       NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_artifact` (`artifact_id`),
    KEY `idx_project_expire` (`project_id`, `expire_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='导出分享链接';

-- ------------------------------------------------------------------------
-- download_record · 下载记录（审计）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `download_record` (
    `id`           BIGINT      NOT NULL AUTO_INCREMENT,
    `artifact_id`  BIGINT      NOT NULL,
    `user_id`      BIGINT      NOT NULL,
    `downloaded_at` DATETIME   NOT NULL,
    `ip_address`   VARCHAR(45) NULL,
    `created_at`   DATETIME    NOT NULL,
    `updated_at`   DATETIME    NOT NULL,
    `created_by`   BIGINT      NULL,
    `updated_by`   BIGINT      NULL,
    PRIMARY KEY (`id`),
    KEY `idx_artifact` (`artifact_id`),
    KEY `idx_user`     (`user_id`, `downloaded_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='下载记录';

-- ========================================================================
-- M8 · 版本控制模块
-- ========================================================================

-- ------------------------------------------------------------------------
-- dataset_version · 数据集版本（决策 25：A/B 类）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `dataset_version` (
    `id`                  BIGINT      NOT NULL AUTO_INCREMENT,
    `project_id`          BIGINT      NOT NULL,
    `version_no`          VARCHAR(32) NOT NULL           COMMENT '语义化+实验标记 v{M}.{m}-exp{ID}',
    `version_type`        CHAR(1)     NOT NULL           COMMENT 'A=导入快照 / B=标注切片',
    `name`                VARCHAR(128) NOT NULL,
    `dataset_id`          BIGINT      NOT NULL,
    `template_version_id` BIGINT      NULL,
    `calibration_id`      BIGINT      NULL,
    `split_id`            BIGINT      NULL,
    `episode_count`       INT         NOT NULL DEFAULT 0,
    `frame_count`         INT         NOT NULL DEFAULT 0,
    `scene_count`         INT         NOT NULL DEFAULT 0,
    `visibility`          VARCHAR(32) NOT NULL DEFAULT 'PROJECT_SHARED' COMMENT 'PRIVATE/PROJECT_SHARED/CROSS_PROJECT_PUBLIC',
    `status`              VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE / ARCHIVED',
    `reflow_trace_id`     BIGINT      NULL               COMMENT '回流溯源 ID（B 类）',
    `created_at`          DATETIME    NOT NULL,
    `updated_at`          DATETIME    NOT NULL,
    `created_by`          BIGINT      NULL,
    `updated_by`          BIGINT      NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_project_version` (`project_id`, `version_no`),
    KEY `idx_dataset`             (`dataset_id`),
    KEY `idx_status_visibility`   (`status`, `visibility`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='数据集版本';

-- ------------------------------------------------------------------------
-- model_version · 模型版本（决策 25：C/D 类）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `model_version` (
    `id`                      BIGINT       NOT NULL AUTO_INCREMENT,
    `project_id`              BIGINT       NOT NULL,
    `version_no`              VARCHAR(32)  NOT NULL       COMMENT '语义化 v{M}.{m}-abl{ID}',
    `version_type`            CHAR(1)      NOT NULL       COMMENT 'C=外部制品 / D=内部训练',
    `name`                    VARCHAR(128) NOT NULL,
    `framework`               VARCHAR(64)  NULL           COMMENT '框架',
    `weights_path`            VARCHAR(512) NULL           COMMENT 'MinIO 路径',
    `sha256`                  VARCHAR(64)  NULL,
    `hyperparams`             JSON         NULL           COMMENT '超参 JSON',
    `source_dataset_version_id` BIGINT    NULL           COMMENT '训练数据集版本',
    `training_job_ref`        VARCHAR(128) NULL           COMMENT '训练任务引用（D 类）',
    `visibility`              VARCHAR(32)  NOT NULL DEFAULT 'PROJECT_SHARED',
    `status`                  VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE / ARCHIVED',
    `created_at`              DATETIME     NOT NULL,
    `updated_at`              DATETIME     NOT NULL,
    `created_by`              BIGINT       NULL,
    `updated_by`              BIGINT       NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_project_version` (`project_id`, `version_no`),
    KEY `idx_source_dataset` (`source_dataset_version_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='模型版本';

-- ------------------------------------------------------------------------
-- prompt_version · 提示词版本（决策 25：E 类）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `prompt_version` (
    `id`         BIGINT      NOT NULL AUTO_INCREMENT,
    `project_id` BIGINT      NOT NULL,
    `version_no` VARCHAR(32) NOT NULL                   COMMENT '语义化 v{M}.{m}',
    `name`       VARCHAR(128) NOT NULL,
    `content`    TEXT        NOT NULL                   COMMENT '提示词全文',
    `visibility` VARCHAR(32) NOT NULL DEFAULT 'PROJECT_SHARED',
    `status`     VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE / ARCHIVED',
    `created_at` DATETIME    NOT NULL,
    `updated_at` DATETIME    NOT NULL,
    `created_by` BIGINT      NULL,
    `updated_by` BIGINT      NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_project_version` (`project_id`, `version_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='提示词版本';

-- ------------------------------------------------------------------------
-- experiment · 消融实验（决策 26：一等实体）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `experiment` (
    `id`                  BIGINT       NOT NULL AUTO_INCREMENT,
    `project_id`          BIGINT       NOT NULL,
    `ablation_group`      VARCHAR(64)  NOT NULL          COMMENT '消融分组',
    `seq`                 INT          NOT NULL          COMMENT '组内序号',
    `name`                VARCHAR(128) NOT NULL,
    `dataset_version_id`  BIGINT       NOT NULL,
    `model_version_id`    BIGINT       NOT NULL,
    `prompt_version_id`   BIGINT       NULL,
    `status`              VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/RUNNING/COMPARED/FAILED',
    `metrics_json`        JSON         NULL              COMMENT '6 类指标',
    `config_snapshot`     JSON         NULL,
    `sample_size`         INT          NULL,
    `created_at`          DATETIME     NOT NULL,
    `updated_at`          DATETIME     NOT NULL,
    `created_by`          BIGINT       NULL,
    `updated_by`          BIGINT       NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_group_seq`      (`ablation_group`, `seq`),
    KEY `idx_project_group`        (`project_id`, `ablation_group`),
    KEY `idx_dataset_version`      (`dataset_version_id`),
    KEY `idx_model_version`        (`model_version_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='消融实验';

-- ------------------------------------------------------------------------
-- version_lineage · 血缘关系（决策 26 / DB-3：独立表存显式边）
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `version_lineage` (
    `id`            BIGINT      NOT NULL AUTO_INCREMENT,
    `project_id`    BIGINT      NOT NULL,
    `source_type`   VARCHAR(16) NOT NULL                COMMENT 'DATASET/MODEL/PROMPT/EXPERIMENT',
    `source_id`     BIGINT      NOT NULL,
    `target_type`   VARCHAR(16) NOT NULL,
    `target_id`     BIGINT      NOT NULL,
    `relation_type` VARCHAR(32) NOT NULL                COMMENT 'DATA_DERIVED/MODEL_TRAINED/PROMPT_APPLIED/ABLATION_COMPARED/REFLOW_GENERATED',
    `created_at`    DATETIME    NOT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_source`           (`source_type`, `source_id`),
    KEY `idx_target`           (`target_type`, `target_id`),
    KEY `idx_project_relation` (`project_id`, `relation_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='血缘关系（DAG 边）';

-- ------------------------------------------------------------------------
-- reflow_trace · 回流溯源
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `reflow_trace` (
    `id`                        BIGINT      NOT NULL AUTO_INCREMENT,
    `project_id`                BIGINT      NOT NULL,
    `source_experiment_id`      BIGINT      NOT NULL,
    `trigger_type`              VARCHAR(32) NOT NULL      COMMENT 'AUTO_THRESHOLD / MANUAL_CONFIRM',
    `reflow_mode`               VARCHAR(16) NOT NULL      COMMENT 'FULL / SLICE / BY_CATEGORY',
    `target_dataset_version_id` BIGINT      NULL          COMMENT '目标数据集版本',
    `task_count`                INT         NOT NULL DEFAULT 0,
    `status`                    VARCHAR(16) NOT NULL DEFAULT 'PENDING_CONFIRM' COMMENT 'PENDING_CONFIRM/REFLOWING/PAUSED/DONE',
    `confirmed_by`              BIGINT      NULL,
    `confirmed_at`              DATETIME    NULL,
    `created_at`                DATETIME    NOT NULL,
    `updated_at`                DATETIME    NOT NULL,
    `created_by`                BIGINT      NULL,
    `updated_by`                BIGINT      NULL,
    PRIMARY KEY (`id`),
    KEY `idx_source_experiment` (`source_experiment_id`),
    KEY `idx_project_status`    (`project_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='回流溯源';

-- ========================================================================
-- I3 · 审计日志模块
-- ========================================================================

-- ------------------------------------------------------------------------
-- operation_log · 操作审计日志（决策 24：全角色关键操作留痕）
-- 只写不更，无 updated_at/updated_by
-- ------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `operation_log` (
    `id`            BIGINT      NOT NULL AUTO_INCREMENT,
    `project_id`    BIGINT      NOT NULL,
    `user_id`       BIGINT      NOT NULL,
    `action`        VARCHAR(64) NOT NULL                COMMENT '动作',
    `resource_type` VARCHAR(32) NOT NULL                COMMENT '资源类型',
    `resource_id`   BIGINT      NULL,
    `detail_json`   JSON        NULL,
    `ip_address`    VARCHAR(45) NULL,
    `created_at`    DATETIME    NOT NULL,
    PRIMARY KEY (`id`),
    KEY `idx_project_action` (`project_id`, `action`, `created_at`),
    KEY `idx_resource`       (`resource_type`, `resource_id`),
    KEY `idx_user`           (`user_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='操作审计日志';

SET FOREIGN_KEY_CHECKS = 1;
