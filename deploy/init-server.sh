#!/usr/bin/env bash
# Kab 生产环境服务器初始化脚本
# 运行环境：阿里云 ECS (Ubuntu 22.04+ / Alinux 3+)，root 执行
# 功能：安装 Docker、创建 /data 目录、配置 logrotate、时区、防火墙建议

set -euo pipefail

echo "=== Kab 服务器初始化开始 $(date) ==="

# 1. 设置时区为 UTC（数据库存储 UTC，展示层转 Asia/Shanghai）
timedatectl set-timezone UTC
echo "时区已设置为 UTC"

# 2. 创建数据目录结构
mkdir -p /data/{mysql,redis,rabbitmq,rustfs,nginx/logs,backup}
chown -R 999:999 /data/mysql      # MySQL uid 999
chown -R 999:999 /data/redis      # Redis uid 999
chown -R 999:999 /data/rabbitmq   # RabbitMQ uid 999
chown -R 1000:1000 /data/rustfs   # RustFS uid 1000
chown -R 101:101 /data/nginx/logs # Nginx uid 101
chmod 750 /data/backup
echo "数据目录创建完成：/data/{mysql,redis,rabbitmq,rustfs,nginx/logs,backup}"

# 3. 配置 logrotate（防止 Docker 容器日志撑爆磁盘）
cat > /etc/logrotate.d/docker-containers <<'EOF'
/var/lib/docker/containers/*/*.log {
    daily
    rotate 7
    compress
    delaycompress
    missingok
    notifempty
    create 640 root root
    maxsize 100M
    copytruncate
}
EOF
echo "logrotate 配置完成：/etc/logrotate.d/docker-containers"

# 4. 调整内核参数（MySQL/Redis 性能优化）
cat > /etc/sysctl.d/99-kab.conf <<'EOF'
# TCP 连接优化
net.core.somaxconn = 65535
net.ipv4.tcp_max_syn_backlog = 65535
net.ipv4.tcp_tw_reuse = 1

# 文件描述符
fs.file-max = 1000000
fs.inotify.max_user_instances = 8192
fs.inotify.max_user_watches = 524288

# 虚拟内存（Redis 需要）
vm.overcommit_memory = 1
vm.swappiness = 10
EOF
sysctl --system >/dev/null
echo "内核参数优化完成"

# 5. 配置 Docker 日志驱动默认 json-file + 大小限制
mkdir -p /etc/docker
cat > /etc/docker/daemon.json <<'EOF'
{
  "log-driver": "json-file",
  "log-opts": {
    "max-size": "100m",
    "max-file": "5"
  },
  "storage-driver": "overlay2",
  "default-ulimits": {
    "nofile": {
      "Name": "nofile",
      "Hard": 65535,
      "Soft": 65535
    }
  }
}
EOF
systemctl restart docker
echo "Docker 日志驱动配置完成并重启"

# 6. 防火墙建议（阿里云安全组为主，此处仅作宿主机兜底）
# 仅开放 22 (SSH)、80 (HTTP)
# 若使用 ufw：
# ufw default deny incoming
# ufw default allow outgoing
# ufw allow 22/tcp
# ufw allow 80/tcp
# ufw enable
echo "防火墙建议：阿里云控制台安全组仅放行 22/80；宿主机可选启用 ufw"

# 7. 创建部署用户（可选，建议用 root 部署，或创建 deploy 用户加 docker 组）
# useradd -m -s /bin/bash deploy
# usermod -aG docker deploy
# echo "deploy 用户已创建并加入 docker 组"

echo "=== Kab 服务器初始化完成 $(date) ==="
echo ""
echo "下一步："
echo "  1. 将 deploy/ 目录上传到服务器 ~/kab-deploy/"
echo "  2. cd ~/kab-deploy && docker compose -f docker-compose.prod.yml --env-file .env.prod up -d"
echo "  3. 等待健康检查通过，访问 http://123.57.21.28/demo.html"