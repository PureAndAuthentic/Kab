package com.kab.infra.storage;

import java.io.InputStream;
import java.time.Duration;
import java.util.List;

/**
 * 对象存储抽象（I5 文件存储横切能力）。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §2.3（大文件预签名直传，后端只签名与登记）、
 * §1.2 决策 G（RustFS S3 兼容服务端，客户端用 MinIO Java SDK 8.5.x）。
 *
 * <p>桶规划：{@code kab-raw} / {@code kab-pointcloud} / {@code kab-models} /
 * {@code kab-exports} / {@code kab-archive}（03 文档 §5.1）。
 */
public interface StorageService {

    /**
     * 生成预签名 PUT URL（浏览器直传）。
     *
     * @param bucket    桶名
     * @param objectKey 对象键
     * @param ttl       有效期
     * @return 预签名 URL
     */
    String presignPut(String bucket, String objectKey, Duration ttl);

    /**
     * 生成预签名 GET URL（浏览器直下）。
     *
     * @param bucket    桶名
     * @param objectKey 对象键
     * @param ttl       有效期
     * @return 预签名 URL
     */
    String presignGet(String bucket, String objectKey, Duration ttl);

    /**
     * 上传对象（后端写入场景，如导出产物）。
     *
     * @param bucket      桶名
     * @param objectKey   对象键
     * @param content     内容
     * @param contentType MIME 类型
     */
    void putObject(String bucket, String objectKey, byte[] content, String contentType);

    /**
     * 读取对象。
     *
     * @param bucket  桶名
     * @param objectKey 对象键
     * @return 输入流（调用方负责关闭）
     */
    InputStream getObject(String bucket, String objectKey);

    /**
     * 按字节范围读取对象（COPC 点云取块依赖 HTTP Range）。
     *
     * @param bucket   桶名
     * @param objectKey 对象键
     * @param offset   起始偏移
     * @param length   读取长度
     * @return 输入流（调用方负责关闭）
     */
    InputStream getObjectRange(String bucket, String objectKey, long offset, long length);

    /**
     * 对象是否存在。
     *
     * @param bucket    桶名
     * @param objectKey 对象键
     * @return 是否存在
     */
    boolean objectExists(String bucket, String objectKey);

    /**
     * 删除对象。
     *
     * @param bucket    桶名
     * @param objectKey 对象键
     */
    void removeObject(String bucket, String objectKey);

    /**
     * 桶是否存在。
     *
     * @param bucket 桶名
     * @return 是否存在
     */
    boolean bucketExists(String bucket);

    /**
     * 确保桶存在（不存在则创建）。
     *
     * @param bucket 桶名
     */
    void ensureBucket(String bucket);

    /* ==================== 分片上传（大文件直传） ==================== */

    /**
     * 发起分片上传。
     *
     * @param bucket      桶名
     * @param objectKey   对象键
     * @param contentType MIME 类型
     * @return uploadId
     */
    String createMultipartUpload(String bucket, String objectKey, String contentType);

    /**
     * 生成分片预签名 PUT URL。
     *
     * @param bucket    桶名
     * @param objectKey 对象键
     * @param uploadId  分片上传 ID
     * @param partNumber 分片编号（1-based）
     * @param ttl       有效期
     * @return 预签名 URL
     */
    String presignMultipartPart(String bucket, String objectKey, String uploadId, int partNumber, Duration ttl);

    /**
     * 完成分片上传。
     *
     * @param bucket    桶名
     * @param objectKey 对象键
     * @param uploadId  分片上传 ID
     * @param parts     已上传分片列表（partNumber -> ETag）
     */
    void completeMultipartUpload(String bucket, String objectKey, String uploadId,
                                 List<CompletedPart> parts);

    /**
     * 中止分片上传（清理已上传分片）。
     *
     * @param bucket    桶名
     * @param objectKey 对象键
     * @param uploadId  分片上传 ID
     */
    void abortMultipartUpload(String bucket, String objectKey, String uploadId);

    /**
     * 已完成分片信息。
     *
     * @param partNumber 分片编号
     * @param etag       分片 ETag
     */
    record CompletedPart(int partNumber, String etag) {
    }
}
