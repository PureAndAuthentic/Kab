package com.kab.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * 对象存储（RustFS / S3 兼容）配置。
 *
 * <p>设计依据：docs/design/02.整体架构设计.md §1.2 决策 G（RustFS，客户端仍用 MinIO Java SDK 8.5.x）、
 * docs/design/03.数据库设计.md §5.1（5 个业务桶）。
 */
@ConfigurationProperties(prefix = "kab.storage")
public class StorageProperties {

    /** S3 端点地址（容器内为 http://rustfs:9000，本机为 http://localhost:9002） */
    private String endpoint = "http://localhost:9002";

    /** 访问密钥 */
    private String accessKey = "kab_admin";

    /** 密钥 */
    private String secretKey = "kab_super_secret_password";

    /** 区域 */
    private String region = "us-east-1";

    /** 预签名 URL 有效期 */
    private Duration presignTtl = Duration.ofMinutes(15);

    /** 桶名 */
    private Buckets buckets = new Buckets();

    public String getEndpoint() {
        return endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    public String getAccessKey() {
        return accessKey;
    }

    public void setAccessKey(String accessKey) {
        this.accessKey = accessKey;
    }

    public String getSecretKey() {
        return secretKey;
    }

    public void setSecretKey(String secretKey) {
        this.secretKey = secretKey;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public Duration getPresignTtl() {
        return presignTtl;
    }

    public void setPresignTtl(Duration presignTtl) {
        this.presignTtl = presignTtl;
    }

    public Buckets getBuckets() {
        return buckets;
    }

    public void setBuckets(Buckets buckets) {
        this.buckets = buckets;
    }

    /**
     * 业务桶名。
     *
     * <p>对应 03 文档 §5.1：原始数据 / 点云 / 模型权重 / 导出产物 / 冷归档。
     */
    public static class Buckets {
        private String raw = "kab-raw";
        private String pointcloud = "kab-pointcloud";
        private String models = "kab-models";
        private String exports = "kab-exports";
        private String archive = "kab-archive";

        public String getRaw() {
            return raw;
        }

        public void setRaw(String raw) {
            this.raw = raw;
        }

        public String getPointcloud() {
            return pointcloud;
        }

        public void setPointcloud(String pointcloud) {
            this.pointcloud = pointcloud;
        }

        public String getModels() {
            return models;
        }

        public void setModels(String models) {
            this.models = models;
        }

        public String getExports() {
            return exports;
        }

        public void setExports(String exports) {
            this.exports = exports;
        }

        public String getArchive() {
            return archive;
        }

        public void setArchive(String archive) {
            this.archive = archive;
        }
    }
}
