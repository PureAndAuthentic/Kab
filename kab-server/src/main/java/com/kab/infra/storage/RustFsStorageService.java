package com.kab.infra.storage;

import com.kab.common.enums.ErrorCode;
import com.kab.common.exception.BizException;
import com.kab.config.StorageProperties;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.Signer;
import io.minio.http.Method;
import io.minio.StatObjectArgs;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

/**
 * 基于 MinIO Java SDK 的对象存储实现（对接 RustFS / 任意 S3 兼容端点）。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §1.2 决策 G —— MinIO Java SDK 8.5.x 本身是
 * 通用 S3 客户端，可对接任意 S3 兼容端点；RustFS 未设置 {@code RUSTFS_SERVER_DOMAINS} 时
 * 仅支持 path-style 寻址，而 MinIO SDK 默认即 path-style，兼容无问题。
 *
 * <p>分片上传（multipart upload）通过 OkHttp + AWS v4 签名直接调用 S3 REST API 实现，
 * 因为 MinIO Java SDK 8.5.x 未暴露 CreateMultipartUpload/CompleteMultipartUpload 等 Args 类。
 */
@Service
public class RustFsStorageService implements StorageService {

    private static final Logger log = LoggerFactory.getLogger(RustFsStorageService.class);
    private static final MediaType XML_MEDIA_TYPE = MediaType.parse("application/xml; charset=utf-8");
    private static final OkHttpClient HTTP_CLIENT = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build();

    private final MinioClient client;
    private final StorageProperties properties;
    private final String endpoint;
    private final String accessKey;
    private final String secretKey;
    private final String region;

    public RustFsStorageService(MinioClient client, StorageProperties properties) {
        this.client = client;
        this.properties = properties;
        this.endpoint = properties.getEndpoint().replaceAll("/+$", "");
        this.accessKey = properties.getAccessKey();
        this.secretKey = properties.getSecretKey();
        this.region = properties.getRegion();
    }

    @Override
    public String presignPut(String bucket, String objectKey, Duration ttl) {
        try {
            return client.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(Method.PUT)
                    .bucket(bucket)
                    .object(objectKey)
                    .expiry((int) Math.min(ttl.toSeconds(), 7 * 24 * 3600))
                    .build());
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "生成上传预签名失败：" + e.getMessage());
        }
    }

    @Override
    public String presignGet(String bucket, String objectKey, Duration ttl) {
        try {
            return client.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(Method.GET)
                    .bucket(bucket)
                    .object(objectKey)
                    .expiry((int) Math.min(ttl.toSeconds(), 7 * 24 * 3600))
                    .build());
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "生成下载预签名失败：" + e.getMessage());
        }
    }

    @Override
    public void putObject(String bucket, String objectKey, byte[] content, String contentType) {
        try (ByteArrayInputStream in = new ByteArrayInputStream(content)) {
            client.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .stream(in, content == null ? 0 : content.length, -1)
                    .contentType(contentType == null ? "application/octet-stream" : contentType)
                    .build());
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "对象上传失败：" + e.getMessage());
        }
    }

    @Override
    public InputStream getObject(String bucket, String objectKey) {
        try {
            return client.getObject(GetObjectArgs.builder().bucket(bucket).object(objectKey).build());
        } catch (Exception e) {
            throw new BizException(ErrorCode.NOT_FOUND, "对象不存在：" + objectKey);
        }
    }

    @Override
    public InputStream getObjectRange(String bucket, String objectKey, long offset, long length) {
        try {
            return client.getObject(GetObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .offset(offset)
                    .length(length)
                    .build());
        } catch (Exception e) {
            throw new BizException(ErrorCode.NOT_FOUND, "对象范围读取失败：" + objectKey);
        }
    }

    @Override
    public boolean objectExists(String bucket, String objectKey) {
        try {
            client.statObject(StatObjectArgs.builder().bucket(bucket).object(objectKey).build());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void removeObject(String bucket, String objectKey) {
        try {
            client.removeObject(RemoveObjectArgs.builder().bucket(bucket).object(objectKey).build());
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "对象删除失败：" + e.getMessage());
        }
    }

    @Override
    public boolean bucketExists(String bucket) {
        try {
            return client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
        } catch (Exception e) {
            log.warn("检查桶是否存在失败 [{}]: {}", bucket, e.getMessage());
            return false;
        }
    }

    @Override
    public void ensureBucket(String bucket) {
        try {
            if (!client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
                client.makeBucket(MakeBucketArgs.builder().bucket(bucket).region(region).build());
                log.info("已创建桶：{}", bucket);
            }
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "创建桶失败 [" + bucket + "]：" + e.getMessage());
        }
    }

    /* ==================== 分片上传（大文件直传） ==================== */

    @Override
    public String createMultipartUpload(String bucket, String objectKey, String contentType) {
        try {
            String url = String.format("%s/%s/%s?uploads", endpoint, bucket, objectKey);
            Request request = new Request.Builder()
                    .url(url)
                    .post(RequestBody.create("", XML_MEDIA_TYPE))
                    .addHeader("Content-Type", contentType == null ? "application/octet-stream" : contentType)
                    .build();

            Request signed = Signer.signV4S3(request, accessKey, secretKey, region, "s3");
            try (Response response = HTTP_CLIENT.newCall(signed).execute()) {
                if (!response.isSuccessful()) {
                    String body = response.body() != null ? response.body().string() : "";
                    throw new BizException(ErrorCode.INTERNAL_ERROR,
                            "发起分片上传失败 HTTP " + response.code() + ": " + body);
                }
                String responseBody = response.body() != null ? response.body().string() : "";
                return parseUploadId(responseBody);
            }
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "签名算法错误：" + e.getMessage());
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "HTTP 响应读取失败：" + e.getMessage());
        } catch (Exception e) {
            if (e instanceof BizException) throw e;
            throw new BizException(ErrorCode.INTERNAL_ERROR, "发起分片上传失败：" + e.getMessage());
        }
    }

    @Override
    public String presignMultipartPart(String bucket, String objectKey, String uploadId, int partNumber, Duration ttl) {
        try {
            return client.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(Method.PUT)
                    .bucket(bucket)
                    .object(objectKey)
                    .extraQueryParams(Map.of("uploadId", uploadId, "partNumber", String.valueOf(partNumber)))
                    .expiry((int) Math.min(ttl.toSeconds(), 7 * 24 * 3600))
                    .build());
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "生成分片预签名失败：" + e.getMessage());
        }
    }

    @Override
    public void completeMultipartUpload(String bucket, String objectKey, String uploadId,
                                        List<CompletedPart> parts) {
        try {
            String url = String.format("%s/%s/%s?uploadId=%s", endpoint, bucket, objectKey, uploadId);
            String xmlBody = buildCompleteMultipartXml(parts);
            Request request = new Request.Builder()
                    .url(url)
                    .post(RequestBody.create(xmlBody, XML_MEDIA_TYPE))
                    .build();

            Request signed = Signer.signV4S3(request, accessKey, secretKey, region, "s3");
            try (Response response = HTTP_CLIENT.newCall(signed).execute()) {
                if (!response.isSuccessful()) {
                    String body = response.body() != null ? response.body().string() : "";
                    throw new BizException(ErrorCode.INTERNAL_ERROR,
                            "完成分片上传失败 HTTP " + response.code() + ": " + body);
                }
            }
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "签名算法错误：" + e.getMessage());
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "HTTP 响应读取失败：" + e.getMessage());
        } catch (Exception e) {
            if (e instanceof BizException) throw e;
            throw new BizException(ErrorCode.INTERNAL_ERROR, "完成分片上传失败：" + e.getMessage());
        }
    }

    @Override
    public void abortMultipartUpload(String bucket, String objectKey, String uploadId) {
        try {
            String url = String.format("%s/%s/%s?uploadId=%s", endpoint, bucket, objectKey, uploadId);
            Request request = new Request.Builder()
                    .url(url)
                    .delete()
                    .build();

            Request signed = Signer.signV4S3(request, accessKey, secretKey, region, "s3");
            try (Response response = HTTP_CLIENT.newCall(signed).execute()) {
                if (!response.isSuccessful()) {
                    String body = response.body() != null ? response.body().string() : "";
                    throw new BizException(ErrorCode.INTERNAL_ERROR,
                            "中止分片上传失败 HTTP " + response.code() + ": " + body);
                }
            }
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "签名算法错误：" + e.getMessage());
        } catch (IOException e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "HTTP 响应读取失败：" + e.getMessage());
        } catch (Exception e) {
            if (e instanceof BizException) throw e;
            throw new BizException(ErrorCode.INTERNAL_ERROR, "中止分片上传失败：" + e.getMessage());
        }
    }

    /** 解析 CreateMultipartUpload 响应中的 UploadId。 */
    private String parseUploadId(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new ByteArrayInputStream(xml.getBytes()));
            Element root = doc.getDocumentElement();
            return root.getElementsByTagName("UploadId").item(0).getTextContent();
        } catch (Exception e) {
            throw new BizException(ErrorCode.INTERNAL_ERROR, "解析 UploadId 失败：" + e.getMessage());
        }
    }

    /** 构建 CompleteMultipartUpload 请求的 XML body。 */
    private String buildCompleteMultipartXml(List<CompletedPart> parts) {
        String partsXml = parts.stream()
                .map(p -> String.format("<Part><PartNumber>%d</PartNumber><ETag>%s</ETag></Part>",
                        p.partNumber(), p.etag()))
                .collect(Collectors.joining());
        return "<CompleteMultipartUpload xmlns=\"http://s3.amazonaws.com/doc/2006-03-01/\">"
                + partsXml
                + "</CompleteMultipartUpload>";
    }
}