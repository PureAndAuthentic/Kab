#!/usr/bin/env bash
# Kab 生产环境恢复脚本
# 用法：./restore.sh [backup_file_path]
#   不带参数：列出可用备份
#   带参数：恢复指定的 .sql.gz 备份文件

set -euo pipefail

BACKUP_ROOT="/data/backup"
DAILY_DIR="${BACKUP_ROOT}/daily"
WEEKLY_DIR="${BACKUP_ROOT}/weekly"
MONTHLY_DIR="${BACKUP_ROOT}/monthly"

# 加载环境变量
if [[ -f "/root/kab-deploy/.env.prod" ]]; then
    set -a
    source /root/kab-deploy/.env.prod
    set +a
else
    echo "ERROR: .env.prod 不存在"
    exit 1
fi

if [[ $# -eq 0 ]]; then
    echo "=== 可用备份列表 ==="
    echo "--- 每日备份 (最近 7 天) ---"
    ls -lh "${DAILY_DIR}/"kab_*.sql.gz 2>/dev/null | awk '{print $9, $5, $6, $7, $8}' || echo "  无"
    echo "--- 每周备份 (最近 4 周) ---"
    ls -lh "${WEEKLY_DIR}/"kab_weekly_*.sql.gz 2>/dev/null | awk '{print $9, $5, $6, $7, $8}' || echo "  无"
    echo "--- 每月备份 (最近 6 月) ---"
    ls -lh "${MONTHLY_DIR}/"kab_monthly_*.sql.gz 2>/dev/null | awk '{print $9, $5, $6, $7, $8}' || echo "  无"
    echo ""
    echo "用法: $0 <backup_file_path>"
    exit 0
fi

BACKUP_FILE="$1"
if [[ ! -f "${BACKUP_FILE}" ]]; then
    echo "ERROR: 备份文件不存在: ${BACKUP_FILE}"
    exit 1
fi

echo "=== 恢复确认 ==="
echo "备份文件: ${BACKUP_FILE}"
echo "目标数据库: kab (将覆盖现有数据)"
echo "此操作不可逆，请确认继续 (yes/no): "
read -r CONFIRM
if [[ "${CONFIRM}" != "yes" ]]; then
    echo "已取消"
    exit 1
fi

# 停止应用（避免写入冲突）
echo "停止应用容器..."
docker compose -f /root/kab-deploy/docker-compose.prod.yml --env-file /root/kab-deploy/.env.prod stop app

# 恢复数据库
echo "正在恢复 MySQL..."
gunzip -c "${BACKUP_FILE}" | docker exec -i kab-mysql mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" kab

if [[ ${PIPESTATUS[1]} -ne 0 ]]; then
    echo "ERROR: 数据库恢复失败"
    docker compose -f /root/kab-deploy/docker-compose.prod.yml --env-file /root/kab-deploy/.env.prod start app
    exit 1
fi

echo "数据库恢复完成，重启应用..."
docker compose -f /root/kab-deploy/docker-compose.prod.yml --env-file /root/kab-deploy/.env.prod start app

# 等待健康检查
echo "等待应用健康检查..."
for i in {1..30}; do
    if curl -sf http://localhost/health >/dev/null 2>&1; then
        echo "应用已恢复并健康"
        exit 0
    fi
    sleep 2
done
echo "WARN: 应用启动超时，请手动检查 docker compose logs app"