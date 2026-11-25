#!/usr/bin/env bash
set -euo pipefail

ENV_FILE="${ENV_FILE:-/etc/competition-system/competition.env}"
BACKUP_DIR="${BACKUP_DIR:-/var/backups/competition-system}"
RETENTION_DAYS="${RETENTION_DAYS:-14}"

if [[ ! -r "$ENV_FILE" ]]; then
    echo "Cannot read $ENV_FILE" >&2
    exit 1
fi

set -a
# shellcheck disable=SC1090
source "$ENV_FILE"
set +a

mkdir -p "$BACKUP_DIR"
chmod 700 "$BACKUP_DIR"
umask 077

timestamp="$(date +%Y%m%d-%H%M%S)"
database_file="$BACKUP_DIR/database-$timestamp.sql.gz"
uploads_file="$BACKUP_DIR/uploads-$timestamp.tar.gz"

MYSQL_PWD="$DB_PASSWORD" mysqldump \
    --host=127.0.0.1 \
    --user="$DB_USERNAME" \
    --single-transaction \
    --quick \
    --routines \
    --triggers \
    competition_system | gzip > "$database_file"

tar -czf "$uploads_file" -C "$UPLOAD_DIR" .

find "$BACKUP_DIR" -type f -mtime "+$RETENTION_DAYS" -delete

echo "Database backup: $database_file"
echo "Upload backup: $uploads_file"
