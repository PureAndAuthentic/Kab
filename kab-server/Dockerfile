# ============================================================
# Kab 后端镜像 — 多阶段构建
#
# 阶段 1：JRE 提取 — eclipse-temurin:17-jre-alpine（musl libc 变体）
# 阶段 2：运行镜像 — FROM scratch，仅含 JRE + 应用 jar + 前端静态资源
#
# 设计依据：02.整体架构设计 §1.2 决策 C（JDK 17）、§1.2 决策 E
#   （Spring Boot 静态托管前端 SPA，运行期无 Nginx）。
# 构建上下文：Kab 项目根目录（即执行 docker build 时位于仓库根）。
# ============================================================

# ---------- 阶段 1：提取 Temurin 17 JRE（musl） ----------
FROM eclipse-temurin:17-jre-alpine AS jre

# ---------- 阶段 2：运行镜像（scratch） ----------
FROM scratch

WORKDIR /app

# 带入 musl libc 运行时、根证书、用户/组、busybox 探针、/tmp 目录（scratch 无 shell，需手动拷贝；
# /tmp 供 Tomcat tempDir 使用，缺失会导致 WebServer 启动失败）
COPY --from=jre /opt/java/openjdk /opt/java/openjdk
COPY --from=jre /etc/ssl/certs /etc/ssl/certs
COPY --from=jre /etc/passwd /etc/passwd
COPY --from=jre /etc/group /etc/group
COPY --from=jre /bin/busybox /busybox
COPY --from=jre /lib/ld-musl-x86_64.so.1 /lib/ld-musl-x86_64.so.1
COPY --from=jre /tmp /tmp

# 后端应用 jar（由仓库根 kab-server/target/ 提供，见 Makefile/scripts）
COPY kab-server/target/kab-server.jar /app/kab-server.jar

# 前端 SPA 静态资源（Spring Boot WebMvcConfig 托管 /app/static，SPA fallback）
COPY kab-web/dist /app/static

ENV JAVA_HOME=/opt/java/openjdk
ENV PATH=$JAVA_HOME/bin:$PATH
ENV TZ=UTC
ENV SPRING_PROFILES_ACTIVE=prod
ENV SERVER_PORT=8080
# 前端静态资源位置：容器内文件系统（非 classpath）
ENV WEB_STATIC_LOCATIONS=file:/app/static/

EXPOSE 8080

# 默认以 root (uid 0) 运行：/etc/passwd 已由 jre 阶段带入，uid 0 可解析；
# scratch 无 chown，文件权限继承 COPY 源，root 能确保读取 jar 与静态资源。
ENTRYPOINT ["java","-jar","/app/kab-server.jar"]
