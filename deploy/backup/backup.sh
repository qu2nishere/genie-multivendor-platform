#!/usr/bin/env bash
# Sao lưu bổ sung cho production (TECH_STACK mục 16.9, ADR 0010).
# Lớp chính: RDS automated backups 7 ngày + snapshot trước mỗi release (AWS lo); S3 có SSE + versioning cho kyc-dossiers.
# Script này thêm một bản pg_dump logic ra ổ VPS / EC2 — dễ khôi phục sang máy khác hoặc sang PostgreSQL máy dev:
#   cron: 0 2 * * *  /home/deploy/genie/deploy/backup/backup.sh      → giữ 7 bản ở $BACKUP_DIR/pg
# Dùng image postgres:16-alpine để có pg_dump đúng phiên bản (không cần cài client trên máy chủ).
set -euo pipefail
cd "$(dirname "$0")/.."

# Đọc từng biến thay vì `source .env`: tên tài khoản có dấu cách và chuỗi băm có $$ không phải cú pháp shell.
env_value() { sed -n "s/^$1=//p" .env | tail -n 1 | tr -d '\r' | sed -E "s/^\"(.*)\"\$/\1/; s/^'(.*)'\$/\1/"; }
DB_URL=$(env_value DB_URL)
DB_USER=$(env_value DB_USER)
DB_PASSWORD=$(env_value DB_PASSWORD)

BACKUP_DIR=${BACKUP_DIR:-/backup}
TODAY=$(date +%F)

# jdbc:postgresql://host:port/db?sslmode=require  →  host, port, db
url=${DB_URL#jdbc:postgresql://}
hostport=${url%%/*}
dbname=${url#*/}; dbname=${dbname%%\?*}
host=${hostport%%:*}
port=${hostport##*:}; [ "$port" = "$hostport" ] && port=5432

mkdir -p "$BACKUP_DIR/pg"
docker run --rm -e PGPASSWORD="$DB_PASSWORD" -e PGSSLMODE=require postgres:16-alpine \
  pg_dump -h "$host" -p "$port" -U "$DB_USER" -Fc "$dbname" > "$BACKUP_DIR/pg/$TODAY.dump.part"
# Chỉ thay bản cũ khi dump xong; chỉ dọn bản theo ngày, bản lưu tay trước khi phát hành được giữ lại
mv "$BACKUP_DIR/pg/$TODAY.dump.part" "$BACKUP_DIR/pg/$TODAY.dump"
ls -1t "$BACKUP_DIR"/pg/[0-9]*.dump | tail -n +8 | xargs -r rm --
echo "RDS $host/$dbname → $BACKUP_DIR/pg/$TODAY.dump"

# (Đề xuất) đẩy bản dump lên S3 riêng cho sao lưu: aws s3 cp "$BACKUP_DIR/pg/$TODAY.dump" s3://<bucket-sao-lưu>/pg/
