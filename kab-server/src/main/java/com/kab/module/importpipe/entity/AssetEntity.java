package com.kab.module.importpipe.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.kab.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 资产实体（上传完成登记，决策 7：预签名上传后登记）。
 *
 * <p>对应表：{@code asset}
 * <p>设计依据：docs/design/03.数据库设计.md §3.4.2、docs/design/04.API接口设计.md §3.5
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("asset")
public class AssetEntity extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField("project_id")
    private Long projectId;

    @TableField("dataset_id")
    private Long datasetId;

    @TableField("import_task_id")
    private Long importTaskId;

    @TableField("file_name")
    private String fileName;

    @TableField("file_size")
    private Long fileSize;

    @TableField("storage_path")
    private String storagePath;

    @TableField("etag")
    private String etag;

    @TableField("upload_status")
    private String uploadStatus; // PENDING / UPLOADING / DONE / FAILED
}