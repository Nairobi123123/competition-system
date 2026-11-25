# 竞赛系统 Linux 部署指南

## 目标环境

- Ubuntu 22.04 或 24.04
- 2 核 4G 及以上
- MySQL 8.0
- JDK 17
- Nginx
- 已解析到服务器的正式域名

## 1. 生成发布包

在 Windows 项目根目录执行：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/package-release.ps1
```

生成的 ZIP 位于 `release`。上传到服务器后解压。

## 2. 安装运行环境

```bash
cd competition-system-时间戳
sudo bash deploy/install-server.sh
```

不要直接启动服务，先完成数据库和配置。

安装脚本会启用本项目专用的 MySQL 配置：仅监听本机、使用 `utf8mb4`、
`Asia/Shanghai` 时区和 512MB InnoDB 缓冲池。

## 3. 创建数据库

```bash
sudo mysql
```

```sql
CREATE USER 'competition'@'127.0.0.1' IDENTIFIED BY '替换为强数据库密码';
GRANT ALL PRIVILEGES ON competition_system.* TO 'competition'@'127.0.0.1';
FLUSH PRIVILEGES;
EXIT;
```

导入生产结构：

```bash
sudo mysql < sql/production-schema.sql
```

该脚本不删除数据库、不导入测试账号和演示数据。

## 4. 配置环境变量

```bash
sudo nano /etc/competition-system/competition.env
```

必须修改：

- `DB_PASSWORD`
- `JWT_SECRET`
- `CORS_ALLOWED_ORIGINS`
- `BOOTSTRAP_ADMIN_PASSWORD`
- `SCHOOL_NAME`

生成随机密钥：

```bash
openssl rand -base64 48 | tr -d '/+='
```

禁止把真实环境变量文件提交到 Git。

## 5. 部署应用文件

```bash
sudo install -o competition -g competition -m 644 \
  app/competition-system.jar /opt/competition-system/app/competition-system.jar
sudo rm -rf /opt/competition-system/frontend/*
sudo cp -r frontend/. /opt/competition-system/frontend/
sudo chown -R competition:competition /opt/competition-system/frontend
```

## 6. 配置域名和 HTTPS

编辑 Nginx 域名：

```bash
sudo sed -i 's/competition.example.edu.cn/你的正式域名/g' \
  /etc/nginx/sites-available/competition-system
sudo nginx -t
sudo systemctl reload nginx
```

签发证书：

```bash
sudo apt-get install -y certbot python3-certbot-nginx
sudo certbot --nginx -d 你的正式域名
```

## 7. 启动后端

```bash
sudo systemctl start competition-system
sudo systemctl status competition-system
curl http://127.0.0.1:8080/api/health
```

预期返回：

```json
{"code":200,"msg":"success","data":{"status":"UP"}}
```

首次启动会根据环境变量创建系统管理员。登录后必须立即修改初始密码。

## 8. 防火墙

```bash
sudo ufw allow OpenSSH
sudo ufw allow 'Nginx Full'
sudo ufw enable
```

云服务器安全组同样只开放 `22`、`80`、`443`。

## 9. 备份

```bash
sudo chmod +x deploy/backup.sh
sudo crontab -e
```

每天凌晨 2 点备份：

```text
0 2 * * * ENV_FILE=/etc/competition-system/competition.env /完整路径/deploy/backup.sh >> /var/log/competition-system/backup.log 2>&1
```

备份包括数据库和上传文件，默认保留 14 天。

恢复时先停止后端，再导入数据库备份，并把上传文件恢复到 `UPLOAD_DIR`。

## 10. 升级

```bash
sudo systemctl stop competition-system
sudo cp 新版本/competition-system.jar /opt/competition-system/app/competition-system.jar
sudo rm -rf /opt/competition-system/frontend/*
sudo cp -r 新版本/frontend/. /opt/competition-system/frontend/
sudo chown -R competition:competition /opt/competition-system/frontend
sudo systemctl start competition-system
curl http://127.0.0.1:8080/api/health
```

有数据库变更时，先备份，再按文件名顺序执行新增迁移。
