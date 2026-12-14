package com.kab.module.importpipe.controller;

import com.kab.common.api.PageResult;
import com.kab.common.api.Result;
import com.kab.module.importpipe.dto.AssetCompleteDTO;
import com.kab.module.importpipe.dto.AssetPresignDTO;
import com.kab.module.importpipe.service.AssetService;
import com.kab.module.importpipe.vo.AssetVO;
import com.kab.module.importpipe.vo.AssetPresignVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 资产控制器（预签名上传、上传完成登记）。
 *
 * <p>设计依据：docs/design/04.API接口设计.md §3.5 assets 接口
 */
@Tag(name = "Assets", description = "资产（预签名直传）")
@RestController
@RequestMapping("/api/v1/assets")
@RequiredArgsConstructor
public class AssetController {

    private final AssetService assetService;

    /**
     * 申请预签名上传 URL。
     */
    @Operation(summary = "申请预签名上传 URL")
    @PostMapping("/presign")
    public Result<AssetPresignVO> presignUpload(@Valid @RequestBody AssetPresignDTO dto) {
        return Result.ok(assetService.presignUpload(dto));
    }

    /**
     * 上传完成登记。
     */
    @Operation(summary = "上传完成登记")
    @PostMapping("/{id}/complete")
    public Result<AssetVO> completeUpload(
            @PathVariable Long id,
            @Valid @RequestBody AssetCompleteDTO dto) {
        dto.setAssetId(id);
        return Result.ok(assetService.completeUpload(dto));
    }

    /**
     * 资产列表（游标分页）。
     */
    @Operation(summary = "资产列表")
    @GetMapping
    public Result<PageResult<AssetVO>> list(
            @Parameter(description = "上传状态筛选") @RequestParam(required = false) String status,
            @Parameter(description = "文件名关键字") @RequestParam(required = false) String keyword,
            @Parameter(description = "游标") @RequestParam(required = false) Long cursor,
            @Parameter(description = "页大小", example = "20") @RequestParam(required = false) Integer limit) {
        return Result.ok(assetService.list(status, keyword, cursor, limit));
    }

    /**
     * 资产下载预签名。
     */
    @Operation(summary = "资产下载预签名")
    @GetMapping("/{id}/presign-get")
    public Result<AssetVO.PresignGetVO> presignGet(@PathVariable Long id) {
        return Result.ok(assetService.presignGet(id));
    }
}