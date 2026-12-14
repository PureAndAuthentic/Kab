#!/usr/bin/env bash
# =============================================================================
# Kab 平台 · RustFS 桶初始化（AWS SigV4 签名，无额外客户端依赖）
#
# 桶清单对应 02.整体架构设计 §1.1 与 03.数据库设计 §5.1 冷归档约定：
#   kab-raw         原始采集数据（相机 / 雷达 / IMU 原始流）
#   kab-pointcloud  点云 COPC + 八叉树 LOD 转换产物
#   kab-models      模型权重制品（C 类外部制品 / D 类内部训练）
#   kab-exports     导出产物（各导出格式打包结果）
#   kab-archive     冷归档（annotation_history 按月分区转存，12 个月）
#
# 用法：
#   ./init-buckets.sh              # 创建全部桶（已存在则跳过）
#   ./init-buckets.sh --list       # 仅列出桶
#
# 环境变量（默认取开发环境值）：
#   S3_ENDPOINT / S3_ACCESS_KEY / S3_SECRET_KEY / S3_REGION
# =============================================================================
set -euo pipefail

ENDPOINT="${S3_ENDPOINT:-http://localhost:9002}"
ACCESS_KEY="${S3_ACCESS_KEY:-kab_admin}"
SECRET_KEY="${S3_SECRET_KEY:-kab_super_secret_password}"
REGION="${S3_REGION:-us-east-1}"

BUCKETS=(kab-raw kab-pointcloud kab-models kab-exports kab-archive)

# --- SigV4 基础件 -----------------------------------------------------------
HOST="$(printf '%s' "$ENDPOINT" | sed -E 's#^https?://##')"
AMZ_DATE="$(date -u +%Y%m%dT%H%M%SZ)"
DATE_STAMP="${AMZ_DATE:0:8}"
PAYLOAD_HASH="$(printf '' | openssl dgst -sha256 -hex | awk '{print $NF}')"

hex() { od -An -tx1 | tr -d ' \n'; }

# hmac_hex <hex-key> <data>  → 十六进制摘要
hmac_hex() {
  printf '%s' "$2" \
    | openssl dgst -sha256 -mac HMAC -macopt "hexkey:$1" -binary \
    | hex
}

# sign_request <method> <path>  → 打印 Authorization 头值
sign_request() {
  local method="$1" path="$2"

  # CanonicalRequest
  local canonical_headers canonical_request canonical_hash
  canonical_headers="host:${HOST}"$'\n'"x-amz-content-sha256:${PAYLOAD_HASH}"$'\n'"x-amz-date:${AMZ_DATE}"$'\n'
  canonical_request="${method}"$'\n'"${path}"$'\n\n'"${canonical_headers}"$'\n'"host;x-amz-content-sha256;x-amz-date"$'\n'"${PAYLOAD_HASH}"
  canonical_hash="$(printf '%s' "$canonical_request" | openssl dgst -sha256 -hex | awk '{print $NF}')"

  # StringToSign
  local string_to_sign
  string_to_sign="AWS4-HMAC-SHA256"$'\n'"${AMZ_DATE}"$'\n'"${DATE_STAMP}/${REGION}/s3/aws4_request"$'\n'"${canonical_hash}"

  # SigningKey
  local k_date k_region k_service k_signing signature
  k_date="$(hmac_hex "$(printf 'AWS4%s' "$SECRET_KEY" | hex)" "$DATE_STAMP")"
  k_region="$(hmac_hex "$k_date" "$REGION")"
  k_service="$(hmac_hex "$k_region" "s3")"
  k_signing="$(hmac_hex "$k_service" "aws4_request")"
  signature="$(hmac_hex "$k_signing" "$string_to_sign")"

  echo "AWS4-HMAC-SHA256 Credential=${ACCESS_KEY}/${DATE_STAMP}/${REGION}/s3/aws4_request, SignedHeaders=host;x-amz-content-sha256;x-amz-date, Signature=${signature}"
}

# call <method> <path>  → 打印 HTTP 状态码
call() {
  local method="$1" path="$2" auth
  auth="$(sign_request "$method" "$path")"
  curl -sS -o /dev/null -w '%{http_code}' -X "$method" "${ENDPOINT}${path}" \
    -H "Host: ${HOST}" \
    -H "x-amz-date: ${AMZ_DATE}" \
    -H "x-amz-content-sha256: ${PAYLOAD_HASH}" \
    -H "Authorization: ${auth}" \
    --max-time 30
}

# --- 动作 -------------------------------------------------------------------
if [[ "${1:-}" == "--list" ]]; then
  echo "=== 桶列表（${ENDPOINT}）==="
  auth="$(sign_request GET /)"
  curl -sS "${ENDPOINT}/" \
    -H "Host: ${HOST}" \
    -H "x-amz-date: ${AMZ_DATE}" \
    -H "x-amz-content-sha256: ${PAYLOAD_HASH}" \
    -H "Authorization: ${auth}" \
    --max-time 30 | tr '<' '\n' | grep -i "^Name>" | sed 's/^Name>//'
  exit 0
fi

echo "=== 创建桶（${ENDPOINT}，region=${REGION}）==="
failed=0
for b in "${BUCKETS[@]}"; do
  case "$(call PUT "/${b}")" in
    200|409)  echo "  ✅ ${b}（已存在或创建成功）" ;;
    *)        echo "  ❌ ${b} 失败（HTTP $code）"; failed=1 ;;
  esac
done

echo "=== 校验（ListBuckets）==="
auth="$(sign_request GET /)"
curl -sS "${ENDPOINT}/" \
  -H "Host: ${HOST}" \
  -H "x-amz-date: ${AMZ_DATE}" \
  -H "x-amz-content-sha256: ${PAYLOAD_HASH}" \
  -H "Authorization: ${auth}" \
  --max-time 30 | tr '<' '\n' | grep -i "^Name>" | sed 's/^Name>/  - /'

exit $failed
