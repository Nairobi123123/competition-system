# 高校大学生学科竞赛管理系统

## 项目结构

```text
competition-system/
├── backend/    Spring Boot 3.2.5 后端
├── frontend/   Vue3 + Vite 前端
├── docs/       需求与原型文档
└── sql/        数据库初始化脚本
```

## 环境要求

- JDK 17
- Maven 3.9.x
- Node.js 18+
- MySQL 9.x

## 数据库

数据库名称：`competition_system`

首次部署执行：

```sql
SOURCE sql/init.sql;
```

注意：`sql/init.sql` 会删除并重建 `competition_system` 数据库。已有数据时不要执行。

正式服务器不要执行 `init.sql`，应使用不含测试账号和演示数据的：

```text
sql/production-schema.sql
```

## 启动后端

```powershell
cd backend
mvn spring-boot:run
```

默认地址：`http://localhost:8080`

数据库默认连接：

```text
用户名：root
密码：${DB_PASSWORD:123456}
```

生产环境请通过环境变量 `DB_PASSWORD` 修改数据库密码，并更换 `application.yml` 中的 JWT 密钥。

已经部署过旧版数据库时，执行一次：

```powershell
mysql -u root -p < sql/migrations/2026-11-16_hardening.sql
mysql -u root -p < sql/migrations/2026-11-16_team_registration.sql
mysql -u root -p < sql/migrations/2026-11-16_work_versions.sql
mysql -u root -p < sql/migrations/2026-11-16_multi_expert_review.sql
mysql -u root -p < sql/migrations/2026-11-16_eligibility_quota.sql
mysql -u root -p < sql/migrations/2026-11-16_notifications_reminders.sql
mysql -u root -p < sql/migrations/2026-11-18_rule_versions.sql
mysql -u root -p < sql/migrations/2026-11-18_full_rule_snapshot.sql
mysql -u root -p < sql/migrations/2026-11-18_fund_payment.sql
mysql -u root -p < sql/migrations/2026-11-18_status_timestamps.sql
mysql -u root -p < sql/migrations/2026-11-18_auth_hardening.sql
mysql -u root -p < sql/migrations/2026-11-18_credit_external_fields.sql
mysql -u root -p < sql/migrations/2026-11-18_integrity_constraints.sql
mysql -u root -p < sql/migrations/2026-11-18_org_student_import.sql
mysql -u root -p < sql/migrations/2026-11-19_competition_categories.sql
mysql -u root -p < sql/migrations/2026-11-19_competition_attachments.sql
mysql -u root -p < sql/migrations/2026-11-23_simplify_award_flow.sql
mysql -u root -p < sql/migrations/2026-11-25_remove_default_password.sql
```

## 启动前端

```powershell
cd frontend
npm ci
npm run dev
```

默认地址：`http://localhost:5174`

生产构建：

```powershell
npm run build
```

构建结果位于 `frontend/dist`。生产部署时应使用 Nginx 提供静态文件，并只将 `/api` 代理到后端 `8080`；上传目录不直接暴露。

完整的 Ubuntu、MySQL、systemd、Nginx、HTTPS 和备份步骤见
`deploy/README-部署指南.md`。发布包可通过
`scripts/package-release.ps1` 生成。

## 测试账号

初始密码均为 `1234`：

| 角色 | 账号 |
|---|---|
| 学生 | 2023001 |
| 教师 | t001 |
| 学院管理员 | c001 |
| 学校管理员 | s001 |
| 评审专家 | e001 |
| 评审专家 | e002 |
| 系统管理员 | admin |

## 安全说明

- 初始化账号使用 BCrypt 哈希保存，开发种子密码仍为 `1234`，正式上线前必须逐个改密。
- 登录认证使用 JWT。
- 修改密码或管理员重置密码后，之前签发的 JWT 会立即失效。
- 连续 5 次登录失败会锁定该账号与来源 IP 组合 15 分钟。
- 管理员新建或重置账号时会生成一次性临时密码，不再统一重置为 `1234`。
- 生产环境使用 `SPRING_PROFILES_ACTIVE=prod`，并必须提供 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`、`JWT_SECRET`、`UPLOAD_DIR`、`CORS_ALLOWED_ORIGINS`；缺少任何一项都会拒绝启动。
- 后端健康检查地址为 `/api/health`，无需登录。
- 作品、证书和发票必须通过鉴权文件接口访问，不再公开映射 `/uploads/**`。
- 测试账号快捷填充只在开发服务器显示，生产构建不包含种子账号；自动登录调试页已删除。
- 经费支付当前为模拟支付：财务人员人工标记 `PAID`，不调用银行接口。
- 获奖登记后由学院核验证书，核验通过即认定，不再经过重复的学校终审。
- 学校名称、学院和专业可由系统管理员在线维护，不需要修改 SQL。
- 竞赛类别可由系统管理员在线新增、改名、启停和排序，不需要修改 SQL；历史“学科”“科创”会迁移为“学科专业”“创新创业”。
- 竞赛档案支持上传一个 PDF、Office 文档、压缩包或图片附件，学生可在已发布竞赛详情页查看和下载。
- 学生账号支持 XLSX/CSV 批量导入，导入时设置本批次统一初始密码，学生首次登录必须改密。
- 不应将本地日志、上传附件、`.idea`、`node_modules` 或 `target` 放入交付包。

业务流程和功能规则见 `docs/报名组队流程说明.md`、`docs/多专家评审说明.md` 等文档。

## 测试

默认单元测试：

```powershell
cd backend
mvn test
```

MySQL 核心链路集成测试需要显式启用，测试会创建并自动删除独立临时数据库：

```powershell
cd backend
$env:RUN_MYSQL_INTEGRATION_TESTS = 'true'
$env:TEST_DB_PASSWORD = '123456'
mvn -q -Dtest=MySQLCoreFlowIntegrationTest test
```
