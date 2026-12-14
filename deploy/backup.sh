#!/usr/bin/env bash
# Kab 生产环境备份脚本
# 运行方式：每日定时任务 (crontab: 0 3 * * * /root/kab-deploy/backup.sh >> /data/backup/backup.log 2>&1)
# 备份内容：MySQL 逻辑备份 + /data 关键目录增量同步
# 保留策略：每日保留 7 天，每周保留 4 周，每月保留 6 个月

set -euo pipefail

BACKUP_ROOT="/data/backup"
DATE=$(date +%Y%m%d_%H%M%S)
DAILY_DIR="${BACKUP_ROOT}/daily"
WEEKLY_DIR="${BACKUP_ROOT}/weekly"
MONTHLY_DIR="${BACKUP_ROOT}/monthly"

mkdir -p "${DAILY_DIR}" "${WEEKLY_DIR}" "${MONTHLY_DIR}"

# 加载环境变量（获取 MYSQL_ROOT_PASSWORD）
if [[ -f "/root/kab-deploy/.env.prod" ]]; then
    set -a
    source /root/kab-deploy/.env.prod
    set +a
else
    echo "ERROR: .env.prod 不存在，无法获取数据库密码"
    exit 1
fi

echo "=== 备份开始 $(date) ==="

# 1. MySQL 逻辑备份（单库 kab）
MYSQL_DUMP_FILE="${DAILY_DIR}/kab_${DATE}.sql.gz"
echo "正在备份 MySQL -> ${MYSQL_DUMP_FILE}"
docker exec kab-mysql mysqldump \
    -uroot -p"${MYSQL_ROOT_PASSWORD}" \
    --single-transaction \
    --routines \
    --triggers \
    --events \
    --hex-blob \
    --quick \
    --lock-tables=false \
    kab | gzip > "${MYSQL_DUMP_FILE}"

if [[ ${PIPESTATUS[0]} -ne 0 ]]; then
    echo "ERROR: MySQL 备份失败"
    rm -f "${MYSQL_DUMP_FILE}"
    exit 1
fi
echo "MySQL 备份完成：$(du -h "${MYSQL_DUMP_FILE}" | cut -f1)"

# 2. 关键数据目录增量同步（使用 rsync，硬链接去重）
# 仅同步 redis、rabbitmq、rustfs 配置/元数据（数据量大的原始文件在 rustfs 内部，由应用层管理生命周期）
RSYNC_OPTS="-a --delete --link-dest=${DAILY_DIR}/latest"
for dir in redis rabbitmq rustfs; do
    SRC="/data/${dir}/"
    DEST="${DAILY_DIR}/${dir}_${DATE}/"
    echo "同步 ${SRC} -> ${DEST}"
    mkdir -p "${DEST}"
    rsync ${RSYNC_OPTS} "${SRC}" "${DEST}"
done

# 3. 更新 latest 软链接（用于下次增量备份的 --link-dest）
ln -sfn "${DAILY_DIR}/redis_${DATE}" "${DAILY_DIR}/latest_redis"
ln -sfn "${DAILY_DIR}/rabbitmq_${DATE}" "${DAILY_DIR}/latest_rabbitmq"
ln -sfn "${DAILY_DIR}/rustfs_${DATE}" "${DAILY_DIR}/latest_rustfs"

# 4. 清理过期备份
# 每日保留 7 天
find "${DAILY_DIR}" -maxdepth 1 -type d -name 'redis_*' -mtime +7 -exec rm -rf {} + 2>/dev/null || true
find "${DAILY_DIR}" -maxdepth 1 -type d -name 'rabbitmq_*' -mtime +7 -exec rm -rf {} + 2>/dev/null || true
find "${DAILY_DIR}" -maxdepth 1 -type d -name 'rustfs_*' -mtime +7 -exec rm -rf {} + 2>/dev/null || true
find "${DAILY_DIR}" -maxdepth 1 -name 'kab_*.sql.gz' -mtime +7 -delete

# 每周备份（周日归档到 weekly，保留 4 周）
if [[ $(date +%u) -eq 7 ]]; then
    WEEKLY_FILE="${WEEKLY_DIR}/kab_weekly_${DATE}.sql.gz"
    cp "${MYSQL_DUMP_FILE}" "${WEEKLY_FILE}"
    find "${WEEKLY_DIR}" -name 'kab_weekly_*.sql.gz' -mtime +28 -delete
    echo "每周归档完成：${WEEKLY_FILE}"
fi

# 每月备份（1号归档到 monthly，保留 6 个月）
if [[ $(date +%d) -eq 01 ]]; then
    MONTHLY_FILE="${MONTHLY_DIR}/kab_monthly_${DATE}.sql.gz"
    cp "${MYSQL_DUMP_FILE}" "${MONTHLY_FILE}"
    find "${MONTHLY_DIR}" -name 'kab_monthly_*.sql.gz' -mtime +180 -delete
    echo "每月归档完成：${MONTHLY_FILE}"
fi

# 5. 校验备份完整性
echo "校验备份文件..."
gzip -t "${MYSQL_DUMP_FILE}" && echo "MySQL 备份校验通过" || echo "WARN: MySQL 备份校验失败"

echo "=== 备份完成 $(date) ==="
echo "备份位置：${BACKUP_ROOT}"
ls -lh "${DAILY_DIR}/" | tail -10