package com.kab.module.importpipe.service;

import com.kab.common.context.ProjectContextHolder;
import com.kab.common.enums.ErrorCode;
import com.kab.common.exception.BizException;
import com.kab.config.StorageProperties;
import com.kab.infra.storage.StorageService;
import com.kab.module.importpipe.dto.AssetCompleteDTO;
import com.kab.module.importpipe.dto.AssetPresignDTO;
import com.kab.module.importpipe.entity.AssetEntity;
import com.kab.module.importpipe.mapper.AssetMapper;
import com.kab.module.importpipe.vo.AssetPresignVO;
import com.kab.module.importpipe.vo.AssetVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 资产服务（预签名上传、上传完成登记）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.5 assets 接口
 * <p>决策 7：预签名直传，后端只签名与登记
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AssetService {

    private final AssetMapper assetMapper;
    private final StorageService storageService;
    private final StorageProperties storageProperties;

    /**
     * 申请预签名上传 URL。
     */
    @Transactional
    public AssetPresignVO presignUpload(AssetPresignDTO dto) {
        Long projectId = ProjectContextHolder.require().projectId();

        // 生成对象键：import/{projectId}/{yyyy}/{MM}/{dd}/{uuid}_{fileName}
        String datePath = java.time.LocalDate.now().toString().replace("-", "/");
        String objectKey = String.format("import/%d/%s/%s_%s", projectId, datePath, UUID.randomUUID(), dto.getFileName());

        // 创建资产记录（PENDING）
        AssetEntity asset = new AssetEntity();
        asset.setProjectId(projectId);
        asset.setFileName(dto.getFileName());
        asset.setFileSize(dto.getSizeBytes());
        asset.setStoragePath(objectKey);
        asset.setUploadStatus("PENDING");
        assetMapper.insert(asset);

        // 生成预签名
        Duration ttl = Duration.ofHours(1);
        String bucket = storageProperties.getBuckets().getRaw();
        storageService.ensureBucket(bucket);

        AssetPresignVO vo = new AssetPresignVO();
        vo.setAssetId(asset.getId());
        vo.setObjectKey(objectKey);
        vo.setExpiresAt(java.time.OffsetDateTime.now().plus(ttl));

        if (Boolean.TRUE.equals(dto.getChunked()) || dto.getSizeBytes() > 100 * 1024 * 1024) {
            // 分片上传：partSize 8MB~1GB，默认 8MB
            long partSize = Math.min(Math.max(8 * 1024 * 1024, dto.getSizeBytes() / 10000 + 1), 1024 * 1024 * 1024);
            String uploadId = storageService.createMultipartUpload(bucket, objectKey, dto.getContentType());
            int partCount = (int) Math.ceil((double) dto.getSizeBytes() / partSize);

            AssetPresignVO.MultipartInfo multipart = new AssetPresignVO.MultipartInfo();
            multipart.setUploadId(uploadId);
            multipart.setPartSize(partSize);
            multipart.setParts(java.util.stream.IntStream.rangeClosed(1, partCount)
                    .mapToObj(partNumber -> {
                        String url = storageService.presignMultipartPart(bucket, objectKey, uploadId, partNumber, ttl);
                        AssetPresignVO.MultipartInfo.PartPresignVO part = new AssetPresignVO.MultipartInfo.PartPresignVO();
                        part.setPartNumber(partNumber);
                        part.setUploadUrl(url);
                        return part;
                    })
                    .collect(Collectors.toList()));
            vo.setMultipart(multipart);
        } else {
            // 单片上传
            String uploadUrl = storageService.presignPut(bucket, objectKey, ttl);
            vo.setUploadUrl(uploadUrl);
        }

        return vo;
    }

    /**
     * 上传完成登记。
     */
    @Transactional
    public AssetVO completeUpload(AssetCompleteDTO dto) {
        Long projectId = ProjectContextHolder.require().projectId();

        AssetEntity asset = assetMapper.selectById(dto.getAssetId());
        if (asset == null || !asset.getProjectId().equals(projectId)) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        // 校验 ETag
        String etag = dto.getEtag();
        if (etag == null || etag.isBlank()) {
            List<String> partsEtags = dto.getPartsEtags();
            if (partsEtags == null || partsEtags.isEmpty()) {
                throw new BizException(ErrorCode.IMPORT_ETAG_MISSING);
            }
            // 分片上传：完成分片上传
            String bucket = storageProperties.getBuckets().getRaw();
            List<StorageService.CompletedPart> parts = partsEtags.stream()
                    .map(e -> new StorageService.CompletedPart(
                            partsEtags.indexOf(e) + 1, e.replace("\"", "")))
                    .collect(Collectors.toList());
            storageService.completeMultipartUpload(bucket, asset.getStoragePath(),
                    asset.getStoragePath().contains("uploadId=") ? "" : "", parts);
            // ETag 由 completeMultipartUpload 返回，这里暂用第一个 part 的 ETag
            etag = partsEtags.get(0);
        }

        asset.setEtag(etag);
        asset.setUploadStatus("DONE");
        assetMapper.updateById(asset);

        return toVO(asset);
    }

    /**
     * 资产列表。
     */
    public com.kab.common.api.PageResult<AssetVO> list(String status, String keyword, Long cursor, Integer limit) {
        Long projectId = ProjectContextHolder.require().projectId();

        com.baomidou.mybatisplus.extension.plugins.pagination.Page<AssetEntity> page =
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(1, limit != null ? limit : 20, false);
        if (cursor != null && cursor > 0) {
            page.setCurrent((int) (cursor / (limit != null ? limit : 20) + 1));
        }

        com.baomidou.mybatisplus.core.metadata.IPage<AssetEntity> result = assetMapper.selectPage(page,
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<AssetEntity>lambdaQuery()
                        .eq(AssetEntity::getProjectId, projectId)
                        .eq(status != null && !status.isBlank(), AssetEntity::getUploadStatus, status)
                        .like(keyword != null && !keyword.isBlank(), AssetEntity::getFileName, keyword)
                        .orderByDesc(AssetEntity::getId));

        List<AssetVO> records = result.getRecords().stream().map(this::toVO).collect(Collectors.toList());
        String nextCursor = records.isEmpty() ? null : String.valueOf(records.get(records.size() - 1).getId());
        return com.kab.common.api.PageResult.of(records, nextCursor);
    }

    /**
     * 资产下载预签名。
     */
    public AssetVO.PresignGetVO presignGet(Long id) {
        Long projectId = ProjectContextHolder.require().projectId();

        AssetEntity asset = assetMapper.selectOne(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<AssetEntity>lambdaQuery()
                        .eq(AssetEntity::getId, id)
                        .eq(AssetEntity::getProjectId, projectId));
        if (asset == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }

        Duration ttl = Duration.ofHours(1);
        String bucket = storageProperties.getBuckets().getRaw();
        String downloadUrl = storageService.presignGet(bucket, asset.getStoragePath(), ttl);

        AssetVO.PresignGetVO vo = new AssetVO.PresignGetVO();
        vo.setAssetId(asset.getId());
        vo.setDownloadUrl(downloadUrl);
        vo.setExpiresAt(java.time.OffsetDateTime.now().plus(ttl));
        return vo;
    }

    private AssetVO toVO(AssetEntity entity) {
        AssetVO vo = new AssetVO();
        vo.setId(entity.getId());
        vo.setProjectId(entity.getProjectId());
        vo.setDatasetId(entity.getDatasetId());
        vo.setImportTaskId(entity.getImportTaskId());
        vo.setFileName(entity.getFileName());
        vo.setFileSize(entity.getFileSize());
        vo.setStoragePath(entity.getStoragePath());
        vo.setEtag(entity.getEtag());
        vo.setUploadStatus(entity.getUploadStatus());
        vo.setCreatedAt(entity.getCreatedAt() != null ? entity.getCreatedAt().atOffset(java.time.ZoneOffset.UTC) : null);
        vo.setUpdatedAt(entity.getUpdatedAt() != null ? entity.getUpdatedAt().atOffset(java.time.ZoneOffset.UTC) : null);
        return vo;
    }
}