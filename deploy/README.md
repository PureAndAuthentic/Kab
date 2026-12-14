# Kab 具身智能数据标注平台 · 基础设施部署

本目录提供开发环境的容器化基础设施，覆盖 `02.整体架构设计.md` §1.1 决策 12
所定义 5 容器拓扑中的 **4 个基础设施容器**（第 5 个 `app` 容器在编码阶段由
`kab-server/Dockerfile` 提供）。

| 服务 | 版本 | 设计依据 |
|---|---|---|
| MySQL | **8.0**（不可降级为 5.7） | `03.数据库设计`：JSON 列类型、降序索引 `idx_pool_cursor`、`annotation_history` RANGE 分区 |
| Redis | 7-alpine | 抢单互斥锁 / 租约到期 ZSET / 池计数 / 看板缓存（决策 11/13/22） |
| RabbitMQ | 3.13-management | 导入 / 导出 / 归档 / 回流异步编排；**无需 delayed-message 插件**，租约到期走 Redis ZSET（前置决策 D4） |
| RustFS | v1.0.7（S3 兼容） | 预签名直传直下；原始数据 / 点云 COPC / 模型权重 / 导出产物 / 冷归档。**替代已归档停更的 MinIO**（02 架构 §1.2 决策 G） |

---

## 一、快速开始

```bash
cd deploy
cp .env.example .env      # 首次必须；生产环境务必修改弱口令
docker compose up -d      # 启动全部服务
docker compose ps         # 查看健康状态
```

健康检查状态变为 `(healthy)` 即表示可服务。MySQL 首次启动需初始化数据目录，约 20~40 秒。

桶初始化（创建 5 个业务桶，S3 SigV4 签名，无需额外客户端）：

```bash
./init-buckets.sh          # 创建并列出桶
./init-buckets.sh --list   # 仅列出
```

桶清单：`kab-raw`（原始数据）、`kab-pointcloud`（点云 COPC）、`kab-models`（模型权重）、
`kab-exports`（导出产物）、`kab-archive`（冷归档，对应 03 文档 §5.1）。

---

## 二、访问入口

> 宿主机端口整体偏移（非默认端口），因为本机已有其他容器占用 `6379` 等默认端口。
> 容器内部仍是标准端口，`kab-network` 内互访请用容器端口（如 `mysql:3306`）。

| 服务 | 宿主机地址 | 凭据 |
|---|---|---|
| MySQL | `localhost:3307` | root / `kab_root_password`，库 `kab` |
| Redis | `localhost:6380` | 密码 `kab_redis_password` |
| RabbitMQ AMQP | `localhost:5673` | `kab` / `kab_password` |
| RabbitMQ 控制台 | http://localhost:15673 | 同上 |
| RustFS S3 API | http://localhost:9002 | `kab_admin` / `kab_super_secret_password` |
| RustFS 控制台 | http://localhost:9003 | 同上 |

### 连通性验证

```bash
# MySQL（应输出 utf8mb4 / UTC / 300）
docker exec kab-mysql mysql -uroot -pkab_root_password -N \
  -e "SELECT @@character_set_server, @@time_zone, @@max_connections;"

# Redis（应输出 PONG）
docker exec kab-redis redis-cli -a kab_redis_password --no-auth-warning PING

# RabbitMQ
docker exec kab-rabbitmq rabbitmq-diagnostics -q ping

# RustFS 健康端点（MinIO 兼容路径同样可用）
curl -f http://localhost:9002/health
curl -f http://localhost:9002/minio/health/live
```

对象读写与 Range（COPC 点云取块依赖）已实测通过：`PUT 200 / GET 200 / Range 206`。

---

## 三、三个必须知道的配置决策

### 3.1 MySQL 为什么用命令行参数而不是挂载 cnf 文件

Docker Desktop（Windows）绑定挂载的文件权限为 `0777`，mysqld 会打印：

```
[Warning] World-writable config file '/etc/mysql/conf.d/kab.cnf' is ignored.
```

并**直接忽略整份配置**，导致字符集、时区、连接数全部静默失效。因此
`docker-compose.yml` 中用 `command:` 的 YAML **列表**形式传入等价参数。

> 使用列表而非 `command: |` 管道块：后者会把 `-- character-set-server=...`
> 拆成独立的 `--` 与参数名两个 token，导致 mysqld 启动失败。

`conf/mysql.cnf` 予以保留，供 **Linux 生产环境**挂载使用（Linux 下权限正常，无此问题）。

### 3.2 Redis 必须是 `noeviction`，不能用 `allkeys-lru`

Redis 承载的 `lease:*`（租约到期 ZSET）与 `lock:claim:*`（抢单互斥锁）属于
**重启/淘汰后不可丢失的运行时状态**。若使用 LRU 淘汰策略，内存压力下会逐出这些键，
后果是**租约任务永不被回收、抢单互斥失效**（违反决策 13 与前置决策 D4）。

故 `conf/redis.conf` 固定 `maxmemory-policy noeviction`，缓存类键一律由应用侧设置 TTL
自然过期。AOF + RDB 双开以保证该状态可恢复。

### 3.3 RustFS 镜像是本地构建的，不是拉取的

MinIO 开源版已被官方归档停更（最后版本 2025-10-16，官方声明停止安全维护、
不再受理漏洞报告，`dl.min.io` 全路径返回 410 Gone），且其镜像在国内网络不可拉取。
RustFS 镜像同样不在任何镜像加速站的缓存中，回源一律限流。

因此 `rustfs/` 目录采用 **官方 GitHub Release 的 musl 静态二进制 + `FROM scratch`**
本地构建，全程不经过任何 Docker Registry：

```bash
cd deploy/rustfs
./fetch-binary.sh              # 取官方二进制（约 300MB，不入库，见 .gitignore）
docker build -t kab/rustfs:latest .
```

镜像内除 rustfs 主程序外，仅额外注入 busybox + musl loader 作为健康探针
（`FROM scratch` 无 shell，无法直接执行健康检查命令）。

> RustFS 寻址：未设 `RUSTFS_SERVER_DOMAINS` 时**仅支持 path-style**。
> 应用侧 MinIO Java SDK 8.5.x 默认即 path-style，兼容无问题；
> 若改用 AWS SDK 需显式 `forcePathStyle(true)`。

> 数据持久化统一使用**命名卷**（`mysql-data` 等），不使用 Windows 绑定挂载，
> 避免 Docker Desktop 下的文件权限与 IO 性能问题。备份请用 `docker volume` 或
> `mysqldump`，不要直接复制卷内文件。

---

## 四、镜像拉取失败处理

本机 Docker Desktop 配置了若干国内镜像加速站，高峰期会返回限流错误：

```
error from registry: 免费节点当前繁忙。… 请使用轩辕镜像专业版
```

处理顺序：

1. **重试**——限流是瞬时的，间隔几分钟后重试通常可成功。
2. **改用显式镜像源拉取，再打回标准标签**（RabbitMQ 即通过此方式成功）：

   ```bash
   docker pull mirror.gcr.io/rabbitmq:3.13-management
   docker tag  mirror.gcr.io/rabbitmq:3.13-management rabbitmq:3.13-management
   docker compose up -d rabbitmq
   ```

3. **走 GitHub API 取 Release 资产**（绕过 github.com 主站不可达，
   `api.github.com` 与 `objects.githubusercontent.com` 通常可达）：

   ```bash
   AID=$(curl -sS https://api.github.com/repos/<owner>/<repo>/releases/latest \
         | grep -B5 '"<asset>"' | grep '"id"' | head -1 | tr -dc '0-9')
   curl -L -H "Accept: application/octet-stream" \
        -o asset.zip "https://api.github.com/repos/<owner>/<repo>/releases/assets/$AID"
   ```

   `deploy/rustfs/fetch-binary.sh` 即此模式的现成脚本。
4. **在 Docker Desktop → Settings → Docker Engine 中调整 `registry-mirrors`**，
   或配置 HTTP/HTTPS 代理后重试。

镜像就绪后 `docker compose up -d` 不会再重复拉取。

---

## 五、停止与清理

```bash
docker compose stop          # 仅停止，保留数据
docker compose down          # 停止并删除容器与网络，保留数据卷
docker compose down -v       # ⚠️ 同时删除数据卷，清空全部数据
```

---

## 六、下一步（进入编码阶段后）

1. 初始化库表：`scripts/sql/schema.sql` → `kab` 库
   （`03.数据库设计` 与 `schema.sql` 已评审对齐，37 表、无物理外键、审计字段齐备）。
2. 应用连接串按第二节的宿主机端口配置：`application.yml` 全部走环境变量外部化。
   对象存储客户端用 **MinIO Java SDK 8.5.x** 对接 RustFS 端点
   （MinIO SDK 本身是通用 S3 客户端，开启 path-style 即可）。
3. 后端：JDK 17 + Spring Boot 3.3.x + MyBatis-Plus（须用 `mybatis-plus-spring-boot3-starter`）。
   运行期建议容器内 `eclipse-temurin:17-jre`；本机若以 JDK 21 编译，须在 pom 固定 `<release>17</release>`。
4. 前端：Node 20+ / Vite 5 / Vue 3.4，由 Spring Boot 静态托管（架构决策 E，运行期无 Nginx）。

---

## 七、当前状态

| 服务 | 状态 | 已验证项 |
|---|---|---|
| MySQL 8.0.46 | ✅ healthy | utf8mb4 / UTC / max_connections=300 |
| Redis 7 | ✅ healthy | noeviction + maxmemory 1GB + 密码认证 |
| RabbitMQ 3.13 | ✅ healthy | `rabbitmq-diagnostics ping` |
| RustFS 1.0.7 | ✅ healthy | S3 鉴权 ListBuckets / PUT 200 / GET 200 / Range 206；5 个业务桶已创建 |

> **安全提示**：本配置面向开发环境，口令均为弱口令且端口直接暴露。
> 生产部署请修改 `.env`、收紧网络暴露面并启用 TLS。
