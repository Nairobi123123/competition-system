# 高校大学生学科竞赛管理系统

覆盖竞赛报名、组队、审核、作品提交、专家评审、获奖核验、学分认定与经费报销的 Web 管理系统，支持学生、指导教师、学院管理员、学校管理员、评审专家、系统管理员六类角色。

- 仓库：<https://github.com/Nairobi123123/competition-system.git>
- 技术栈：Spring Boot 3.2.5 + MyBatis-Plus 3.5.5 + MySQL 8/9 + Vue 3 + Element Plus + Vite 7

## 目录结构

```text
competition-system/
├── backend/            Spring Boot 后端（20 控制器 / 27 服务 / 24 实体 / 24 Mapper）
├── frontend/           Vue 3 前端（42 个页面，按角色分目录）
├── sql/                init.sql（开发）、production-schema.sql（生产）、migrations/（20 个增量脚本）
├── deploy/             Ubuntu 裸机部署套件（systemd / Nginx / MySQL / 备份）
├── scripts/            发布打包与前端 E2E 脚本
├── docs/               需求、业务流程与原型文档
├── Dockerfile.backend  Docker 构建：Maven + JRE 17
├── Dockerfile.frontend Docker 构建：Node + Nginx
├── nginx.docker.conf   容器内 Nginx 配置
└── docker-compose.yml  MySQL + 后端 + 前端编排
```

## 环境要求

| 环境 | 版本 |
|---|---|
| JDK | 17 |
| Maven | 3.9.x |
| Node.js | 18+（实测 22.23.2） |
| MySQL | 8.x / 9.x（实测 9.5.0） |

## 数据库

库名 `competition_system`，字符集 `utf8mb4`。

| 脚本 | 用途 | 是否含测试数据 |
|---|---|---|
| `sql/init.sql` | 开发初始化，**会删除并重建数据库** | 含测试账号与演示数据 |
| `sql/production-schema.sql` | 生产建表 | 不含 |
| `sql/migrations/*.sql` | 旧库增量升级，按文件名顺序执行 | 视脚本而定 |

```powershell
# 开发环境
mysql -u root -p < sql/init.sql

# 生产环境
mysql -u root -p < sql/production-schema.sql
```

## 启动方式

### 方式一：本地开发

```powershell
# 后端（默认 8080）
cd backend
mvn spring-boot:run

# 前端（默认 5174，strictPort）
cd frontend
npm ci
npm run dev
```

### 方式二：直接运行已构建的 jar（无 Maven 时）

```powershell
cd backend
$env:DB_PASSWORD='你的数据库密码'
java -Dfile.encoding=UTF-8 -jar target\competition-system-1.0.0.jar --server.port=8081

cd ..\frontend
$env:VITE_BACKEND_TARGET='http://localhost:8081'
node node_modules\vite\bin\vite.js --port 5175 --host 127.0.0.1
```

### 方式三：Docker Compose

```powershell
cp .env.example .env   # 修改密码、JWT_SECRET、CORS_ALLOWED_ORIGINS
docker compose up -d --build
```

访问 `http://localhost/`。首次启动会导入 `sql/production-schema.sql` 并按环境变量创建系统管理员。

### 方式四：Ubuntu 裸机部署

见 `deploy/README-部署指南.md`（JDK 17、MySQL 8、Nginx、systemd、HTTPS、备份）。

## 配置说明

开发配置 `backend/src/main/resources/application.yml`，生产配置 `application-prod.yml`。

生产必填环境变量（缺项拒绝启动）：

| 变量 | 说明 |
|---|---|
| `SPRING_PROFILES_ACTIVE` | 固定 `prod` |
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | 数据库连接 |
| `JWT_SECRET` | 至少 32 位随机字符 |
| `UPLOAD_DIR` | 上传文件目录 |
| `CORS_ALLOWED_ORIGINS` | 允许跨域的前端地址 |

可选：`JWT_EXPIRE_HOURS`（默认 8）、`DB_POOL_SIZE`（8）、`DB_MIN_IDLE`（2）、`BOOTSTRAP_ADMIN_USERNAME` / `BOOTSTRAP_ADMIN_PASSWORD`、`SCHOOL_NAME`、`LOG_FILE`。

## 测试账号（仅开发环境）

初始密码均为 `1234`：

| 角色 | 账号 |
|---|---|
| 学生 | 2023001 ~ 2023004 |
| 教师 | t001、t002 |
| 学院管理员 | c001 |
| 学校管理员 | s001 |
| 评审专家 | e001、e002 |
| 系统管理员 | admin |

生产环境不包含测试账号；管理员新建或重置账号时生成一次性临时密码，用户首次登录必须改密。

## 测试

```powershell
# 后端单元测试
cd backend
mvn test

# MySQL 核心链路集成测试（会创建并自动删除临时数据库）
$env:RUN_MYSQL_INTEGRATION_TESTS = 'true'
$env:TEST_DB_PASSWORD = '123456'
mvn -q -Dtest=MySQLCoreFlowIntegrationTest test

# 前端端到端测试
powershell -ExecutionPolicy Bypass -File scripts\run-ui-e2e.ps1
```

## 发布打包

```powershell
powershell -ExecutionPolicy Bypass -File scripts\package-release.ps1
```

产出 `release/competition-system-时间戳.zip`，仅包含 jar、前端构建产物、生产建表脚本、迁移脚本与部署套件，不含 `node_modules`、`target`、`.git` 与日志。

## 分支说明

| 分支 | 说明 |
|---|---|
| `main` | 主分支 |
| `codex/org-student-import` | 组织架构与学生导入等后期功能，交付版本所在分支 |
| `feature/*` | 按模块拆分的特性分支（组队、作品版本、多专家评审、资格名额、报表分页、规则版本、通知提醒、端到端测试等） |
| `fix/registration-failure-paths` | 报名失败路径修复 |

## 安全说明

- 密码使用 BCrypt 存储，认证使用 JWT；改密或重置密码后旧令牌立即失效
- 连续 5 次登录失败锁定账号与来源 IP 15 分钟
- 作品、证书、发票必须通过鉴权文件接口访问，上传目录不公开映射
- 生产环境必须替换数据库密码、`JWT_SECRET` 与跨域白名单，不导入 `sql/init.sql`
- 经费支付为模拟支付：财务人工标记已支付，不调用银行接口
- 后端健康检查 `/api/health` 无需登录
