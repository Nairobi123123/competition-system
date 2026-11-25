#!/usr/bin/env bash
set -euo pipefail

if [[ "${EUID}" -ne 0 ]]; then
    echo "Run this script as root." >&2
    exit 1
fi

apt-get update
DEBIAN_FRONTEND=noninteractive apt-get install -y \
    openjdk-17-jre-headless mysql-server nginx curl unzip

if ! id competition >/dev/null 2>&1; then
    useradd --system --home /opt/competition-system --shell /usr/sbin/nologin competition
fi

install -d -o competition -g competition -m 755 /opt/competition-system/app
install -d -o competition -g competition -m 755 /opt/competition-system/frontend
install -d -o competition -g competition -m 750 /var/lib/competition-system/uploads
install -d -o competition -g competition -m 750 /var/log/competition-system
install -d -o root -g competition -m 750 /etc/competition-system
install -d -o root -g root -m 700 /var/backups/competition-system

if [[ ! -f /etc/competition-system/competition.env ]]; then
    install -o root -g competition -m 640 \
        "$(dirname "$0")/competition.env.example" \
        /etc/competition-system/competition.env
    echo "Created /etc/competition-system/competition.env. Edit it before starting the service."
fi

install -o root -g root -m 644 \
    "$(dirname "$0")/systemd/competition-system.service" \
    /etc/systemd/system/competition-system.service
install -o root -g root -m 644 \
    "$(dirname "$0")/nginx/competition-system.conf" \
    /etc/nginx/sites-available/competition-system
install -o root -g root -m 644 \
    "$(dirname "$0")/mysql/competition-system.cnf" \
    /etc/mysql/mysql.conf.d/competition-system.cnf

ln -sfn /etc/nginx/sites-available/competition-system \
    /etc/nginx/sites-enabled/competition-system
rm -f /etc/nginx/sites-enabled/default
systemctl restart mysql
nginx -t
systemctl daemon-reload
systemctl enable nginx mysql

echo "Server packages and directories are prepared."
echo "Next: import sql/production-schema.sql, edit the environment file, copy the release, and start services."
