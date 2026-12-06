# 理疗陪护系统 AI 开发文档

## 0. 文档用途

本文档用于指导 AI 编码代理从零实现“康复理疗预约与陪护协同系统”第一版。

实现者应遵守以下规则：

1. 本文档是第一版需求、数据、接口和验收的唯一基线。
2. 不得把系统扩展成在线诊断、处方、电子病历或公开医疗服务交易平台。
3. 第一版只服务一个康复机构或社区护理机构，不做多机构 SaaS。
4. 未明确写入本文档的复杂能力，默认不实现。
5. 所有关键业务状态必须由后端校验，不能只依赖前端隐藏按钮。
6. 所有患者、家属、理疗师、陪护员和费用数据必须按角色和归属校验。
7. 代码必须包含数据库迁移、自动化测试、接口文档和部署说明。
8. AI 每完成一个阶段，应运行该阶段测试并提交可回滚的 Git 提交。

## 1. 项目定位

系统名称为“康复理疗预约与陪护协同系统”。

目标用户：

- 患者本人或患者家属。
- 理疗师。
- 陪护员。
- 机构管理员。
- 财务人员。
- 系统管理员。

系统解决以下问题：

- 家属预约理疗和陪护服务依赖电话或人工登记。
- 理疗师和陪护员排班容易冲突。
- 服务过程、签到签退和交接内容不透明。
- 服务异常无法及时上报和处理。
- 服务记录和费用结算分散，难以追踪。
- 人员资质到期缺少提醒。

系统边界：

- 管理预约、排班、派单、签到、陪护交接和结算。
- 记录服务事实，不提供疾病诊断、治疗建议或药品管理。
- 支付在第一版中使用模拟支付，不接真实支付渠道。
- 上门服务只保存服务地址并由管理员人工派单，不实现实时轨迹跟踪。

## 2. 技术架构

### 2.1 技术栈

后端：

- Java 17
- Spring Boot 3.x
- MyBatis-Plus
- RESTful API
- Flyway 数据库迁移
- Spring Security Crypto 或等价 BCrypt 实现

前端：

- Vue 3
- Vite
- Element Plus
- ECharts
- Axios

数据库：

- MySQL 8.x

部署：

- Linux Ubuntu 22.04/24.04
- Nginx
- systemd
- HTTPS

### 2.2 代码结构

建议目录：

```text
rehab-care-system/
├── backend/
│   └── src/main/java/com/rehab/
│       ├── common/
│       ├── config/
│       ├── controller/
│       ├── dto/
│       ├── entity/
│       ├── mapper/
│       ├── service/
│       └── RehabApplication.java
├── frontend/
│   └── src/
│       ├── api/
│       ├── components/
│       ├── layout/
│       ├── router/
│       ├── stores/
│       ├── styles/
│       └── views/
├── docs/
├── sql/
└── deploy/
```

后端包名统一为 `com.rehab`，不得复制竞赛系统的包名、表名和业务状态。

## 3. 角色与权限

| 角色代码 | 角色 | 数据范围 |
|---|---|---|
| `PATIENT` | 患者本人 | 本人档案、本人预约和服务记录 |
| `FAMILY` | 家属 | 被授权管理的患者及对应预约 |
| `THERAPIST` | 理疗师 | 本人排班、本人被分配的预约和服务记录 |
| `CAREGIVER` | 陪护员 | 本人排班、本人被分配的陪护任务和交接记录 |
| `INSTITUTION_ADMIN` | 机构管理员 | 全机构人员、排班、预约、异常和运营数据 |
| `FINANCE` | 财务人员 | 已完成服务的结算、退款和财务报表 |
| `SYS_ADMIN` | 系统管理员 | 账号、角色、基础配置、日志和健康检查 |

权限要求：

- 家属只能管理 `patient_guardian` 中授权的患者。
- 理疗师和陪护员只能查看分配给自己的任务。
- 财务不能修改预约和服务记录。
- 管理员不能查看或修改用户明文密码。
- 系统管理员不能删除审计日志。
- 任何角色都不能直接修改已完成服务的费用金额。

## 4. 核心业务状态

### 4.1 预约状态

| 状态 | 含义 |
|---|---|
| `PENDING_CONFIRMATION` | 家属已提交，等待机构确认 |
| `CONFIRMED` | 机构已确认，等待派单 |
| `ASSIGNED` | 已安排理疗师，必要时已安排陪护员 |
| `IN_PROGRESS` | 已签到，服务进行中 |
| `PENDING_FAMILY_CONFIRMATION` | 服务已完成，等待家属确认 |
| `COMPLETED` | 家属确认或系统自动确认 |
| `REJECTED` | 机构拒绝预约 |
| `CANCELED` | 预约已取消 |
| `DISPUTED` | 家属对服务结果提出异议 |

合法状态转换：

```text
PENDING_CONFIRMATION
  → CONFIRMED
  → REJECTED
  → CANCELED

CONFIRMED
  → ASSIGNED
  → CANCELED

ASSIGNED
  → IN_PROGRESS
  → ASSIGNED（改派）
  → CANCELED

IN_PROGRESS
  → PENDING_FAMILY_CONFIRMATION

PENDING_FAMILY_CONFIRMATION
  → COMPLETED
  → DISPUTED

DISPUTED
  → COMPLETED
```

不允许跳过前置状态。

### 4.2 人员状态

```text
ACTIVE
SUSPENDED
INACTIVE
```

`SUSPENDED` 或 `INACTIVE` 人员不能接受新任务。

### 4.3 资质状态

```text
VALID
EXPIRING
EXPIRED
REVOKED
```

资质到期日早于当前日期时为 `EXPIRED`；30 天内到期为 `EXPIRING`。

### 4.4 结算状态

```text
UNSETTLED
PENDING_PAYMENT
PAID
REFUNDED
CANCELED
```

第一版只允许模拟支付。

### 4.5 异常状态

```text
OPEN
PROCESSING
RESOLVED
CLOSED
```

## 5. 核心业务流程

### 5.1 预约流程

1. 家属选择已授权患者。
2. 选择服务项目、机构或上门服务、预约日期和时间。
3. 填写联系人、联系电话、地址和备注。
4. 系统检查服务时间是否在机构营业时间内。
5. 系统检查患者在同一时间段是否已有有效预约。
6. 提交后状态为 `PENDING_CONFIRMATION`。

### 5.2 确认和派单

1. 管理员查看待确认预约。
2. 管理员确认预约或填写原因后拒绝。
3. 确认后选择理疗师；需要陪护服务时选择陪护员。
4. 系统检查人员状态、资质、技能、排班和时间冲突。
5. 全部人员分配成功后，预约状态变为 `ASSIGNED`。
6. 系统向家属和分配人员发送消息。

### 5.3 服务执行

1. 理疗师在预约开始前 30 分钟至开始后 30 分钟内签到。
2. 管理员可以在填写原因后人工补签。
3. 签到后预约变为 `IN_PROGRESS`。
4. 理疗师填写服务记录，陪护员填写交接记录。
5. 服务结束后由理疗师提交完成。
6. 预约进入 `PENDING_FAMILY_CONFIRMATION`。

### 5.4 家属确认

1. 家属查看服务记录和陪护交接。
2. 家属确认无误后预约变为 `COMPLETED`。
3. 家属有异议时填写原因，预约变为 `DISPUTED`。
4. 管理员处理异议后可将预约转为 `COMPLETED`。
5. 72 小时内未操作时，系统自动确认并记录“系统超时自动确认”。

### 5.5 结算

1. 只有 `COMPLETED` 预约可以生成结算单。
2. 结算金额来自服务项目价格，不从前端自由传入。
3. 财务将结算单标记为待支付、已支付或已退款。
4. 模拟支付必须记录操作人和操作时间。

## 6. 功能需求

### 6.1 登录与账号

- 用户名和密码登录。
- JWT 有效期默认 8 小时。
- 密码使用 BCrypt 保存。
- 修改密码后旧 Token 失效。
- 连续 5 次登录失败锁定账号与来源 IP 15 分钟。
- 新增账号必须指定合法角色、状态和联系方式。
- 不能停用自己。
- 不能停用最后一个有效系统管理员。

### 6.2 患者与家属

- 患者档案包含姓名、性别、出生日期、联系电话、紧急联系人、服务地址和备注。
- 家属与患者通过授权关系绑定。
- 授权关系包含与患者关系、是否主联系人、是否可预约、是否可确认。
- 家属只能查看被授权患者。
- 删除患者采用逻辑删除；存在预约时禁止物理删除。

### 6.3 人员与资质

- 人员档案包含工号、姓名、类型、联系电话、状态、服务人数上限和备注。
- 理疗师和陪护员分别维护技能标签。
- 资质包含证书编号、证书名称、发证机构、生效日、到期日和附件。
- 过期资质不能用于新派单。
- 资质到期前 30 天生成一次去重提醒。

### 6.4 服务项目

- 服务项目包含名称、类型、时长、价格、是否需要陪护、必需技能、启用状态和说明。
- 派单时理疗师必须具有服务项目要求的技能。
- 价格必须大于 0。
- 已产生预约的服务项目只能停用，不能物理删除。

### 6.5 排班

- 管理员按人员、日期和时间段维护可服务排班。
- 排班时间段不能与同一人员的其他有效排班重叠。
- 停用的排班不能接受新预约。
- 已分配预约的人员排班变更前必须处理相关预约。
- 每人每天最大任务数由管理员配置，默认 8。

### 6.6 预约

- 家属只能预约当前启用的服务项目。
- 预约时间不能早于当前时间。
- 开始时间必须早于结束时间。
- 同一患者不允许存在时间重叠的有效预约。
- 同一理疗师和陪护员不允许存在时间重叠的有效任务。
- 上门服务必须有完整地址。
- 机构服务不需要地址。
- 预约创建后不能直接修改患者、服务项目和时间；需要取消后重新预约。
- 创建预约时复制服务名称、时长和价格快照，后续服务项目改价不影响已有预约。

### 6.7 派单

- 管理员确认预约后才能派单。
- 理疗师必选；是否需要陪护员由服务项目决定。
- 理疗师必须具备服务项目要求的技能。
- 系统必须再次检查人员资质和时间冲突。
- 改派时必须记录原人员、新人员、操作人、时间和原因。
- 服务开始后不能改派。

### 6.8 签到与服务记录

- 签到时间不能早于预约开始前 30 分钟。
- 超过开始后 30 分钟必须由管理员补签并填写原因。
- 服务结束时间必须晚于签到时间。
- 服务记录包含服务摘要、观察情况、家属沟通事项和下一步安排。
- 服务记录不能包含处方或明确诊断结论。
- 提交完成前必须填写服务摘要。

### 6.9 陪护交接

- 有陪护员的预约必须提交一条交接记录。
- 交接记录包含患者状态、已协助事项、注意事项、交接时间和提交人。
- 家属确认前可以撤回修改；家属确认后不可修改。

### 6.10 异常事件

- 家属、理疗师、陪护员和管理员都可以上报异常。
- 异常包含类型、严重程度、描述、发生时间、附件和处理状态。
- 严重异常必须立即通知所有机构管理员。
- 未关闭的异常不阻止预约完成记录，但会进入管理员待办。
- 异常处理必须记录处理人和处理说明。

### 6.11 家属确认与评价

- 家属只能确认自己被授权的预约。
- 确认和异议操作必须记录时间和操作人。
- 家属确认后可以提交一次评价，评分范围 1 至 5 分。
- 同一预约只能有一条有效评价。

### 6.12 结算

- 结算单由完成预约生成。
- 金额、服务项目、患者和预约信息不可由前端任意修改。
- 已支付结算不能删除。
- 退款必须填写原因。
- 财务操作写入审计日志。

### 6.13 通知与提醒

必须支持以下站内消息：

- 预约已提交、确认、拒绝、取消。
- 已派单、已改派。
- 服务即将开始。
- 服务完成待家属确认。
- 家属提出异议。
- 异常事件上报和处理。
- 资质即将到期。
- 结算待处理。

提醒任务每天 08:00 执行，同一业务、同一用户、同一天只发送一次。

### 6.14 统计与导出

管理员和财务可查看：

- 今日预约数。
- 已完成服务数。
- 待确认和待派单数量。
- 人员利用率。
- 异常数量和未关闭数量。
- 服务收入。
- 服务项目分布。
- 家属评分平均值。

支持导出预约、服务记录、异常和结算 CSV。

## 7. 页面与路由

### 7.1 公共页面

| 路由 | 页面 |
|---|---|
| `/login` | 登录 |
| `/change-password` | 修改密码 |
| `/profile` | 个人中心 |

### 7.2 家属和患者端

| 路由 | 页面 |
|---|---|
| `/client/dashboard` | 家属工作台 |
| `/client/patients` | 患者管理 |
| `/client/booking` | 新建预约 |
| `/client/appointments` | 我的预约 |
| `/client/appointments/:id` | 预约与服务详情 |
| `/client/messages` | 消息通知 |

### 7.3 理疗师和陪护员端

| 路由 | 页面 |
|---|---|
| `/staff/dashboard` | 今日任务 |
| `/staff/schedule` | 我的排班 |
| `/staff/tasks` | 我的服务任务 |
| `/staff/tasks/:id` | 签到、服务记录和交接 |
| `/staff/messages` | 消息通知 |

### 7.4 机构管理端

| 路由 | 页面 |
|---|---|
| `/admin/dashboard` | 机构工作台 |
| `/admin/appointments` | 预约确认与派单 |
| `/admin/patients` | 患者档案 |
| `/admin/staff` | 人员与资质 |
| `/admin/schedules` | 排班管理 |
| `/admin/services` | 服务项目管理 |
| `/admin/exceptions` | 异常事件 |
| `/admin/settlements` | 结算管理 |
| `/admin/statistics` | 运营统计 |
| `/admin/messages` | 消息通知 |

### 7.5 财务端

| 路由 | 页面 |
|---|---|
| `/finance/dashboard` | 财务工作台 |
| `/finance/settlements` | 结算与退款 |
| `/finance/statistics` | 财务统计 |
| `/finance/messages` | 消息通知 |

### 7.6 系统管理端

| 路由 | 页面 |
|---|---|
| `/sys/users` | 用户管理 |
| `/sys/roles` | 角色权限说明 |
| `/sys/config` | 基础配置 |
| `/sys/logs` | 操作日志 |
| `/sys/health` | 系统状态 |

## 8. 数据模型

所有表使用 `utf8mb4`，时间使用 `DATETIME`，金额使用 `DECIMAL(10,2)`。

### 8.1 sys_user

```text
id BIGINT PK
username VARCHAR(64) UNIQUE
password VARCHAR(128)
real_name VARCHAR(64)
phone VARCHAR(20)
email VARCHAR(64)
role_code VARCHAR(32)
status TINYINT
token_version INT
must_change_password TINYINT
last_login_at DATETIME
create_time DATETIME
update_time DATETIME
deleted TINYINT
```

### 8.2 patient

```text
id BIGINT PK
patient_no VARCHAR(32) UNIQUE
real_name VARCHAR(64)
gender VARCHAR(16)
birth_date DATE
phone VARCHAR(20)
emergency_contact VARCHAR(64)
emergency_phone VARCHAR(20)
service_address VARCHAR(255)
notes VARCHAR(500)
created_by BIGINT
create_time DATETIME
update_time DATETIME
deleted TINYINT
```

### 8.3 patient_guardian

```text
id BIGINT PK
patient_id BIGINT
user_id BIGINT
relation VARCHAR(32)
primary_contact TINYINT
can_book TINYINT
can_confirm TINYINT
create_time DATETIME
UNIQUE(patient_id, user_id)
```

### 8.4 staff_profile

```text
id BIGINT PK
user_id BIGINT UNIQUE
staff_no VARCHAR(32) UNIQUE
staff_type VARCHAR(32)
max_daily_tasks INT
status VARCHAR(32)
notes VARCHAR(500)
create_time DATETIME
update_time DATETIME
```

### 8.5 staff_qualification

```text
id BIGINT PK
staff_id BIGINT
qualification_name VARCHAR(128)
certificate_no VARCHAR(64)
issuer VARCHAR(128)
effective_date DATE
expiry_date DATE
attachment_path VARCHAR(512)
status VARCHAR(32)
create_time DATETIME
update_time DATETIME
```

### 8.6 staff_skill

```text
id BIGINT PK
staff_id BIGINT
skill_code VARCHAR(64)
UNIQUE(staff_id, skill_code)
```

### 8.7 service_item

```text
id BIGINT PK
name VARCHAR(128)
service_type VARCHAR(32)
required_skill_code VARCHAR(64)
duration_minutes INT
price DECIMAL(10,2)
requires_caregiver TINYINT
description VARCHAR(500)
enabled TINYINT
create_time DATETIME
update_time DATETIME
```

### 8.8 staff_schedule

```text
id BIGINT PK
staff_id BIGINT
work_date DATE
start_time TIME
end_time TIME
status VARCHAR(32)
note VARCHAR(255)
created_by BIGINT
create_time DATETIME
UNIQUE(staff_id, work_date, start_time, end_time)
```

### 8.9 appointment

```text
id BIGINT PK
appointment_no VARCHAR(32) UNIQUE
patient_id BIGINT
booked_by BIGINT
service_item_id BIGINT
service_name_snapshot VARCHAR(128)
duration_minutes_snapshot INT
service_price DECIMAL(10,2)
service_mode VARCHAR(32)
appointment_date DATE
start_time TIME
end_time TIME
address VARCHAR(255)
contact_name VARCHAR(64)
contact_phone VARCHAR(20)
patient_note VARCHAR(500)
status VARCHAR(32)
therapist_id BIGINT
caregiver_id BIGINT
confirmed_by BIGINT
confirmed_at DATETIME
reject_reason VARCHAR(255)
cancel_reason VARCHAR(255)
family_confirm_deadline DATETIME
create_time DATETIME
update_time DATETIME
```

### 8.10 assignment_history

```text
id BIGINT PK
appointment_id BIGINT
staff_id BIGINT
staff_role VARCHAR(32)
action VARCHAR(32)
reason VARCHAR(255)
operated_by BIGINT
create_time DATETIME
```

### 8.11 service_record

```text
id BIGINT PK
appointment_id BIGINT UNIQUE
therapist_id BIGINT
check_in_by BIGINT
check_in_at DATETIME
check_in_note VARCHAR(255)
service_started_at DATETIME
service_ended_at DATETIME
service_summary VARCHAR(1000)
observation VARCHAR(500)
family_communication VARCHAR(500)
next_step VARCHAR(500)
completed_by BIGINT
completed_at DATETIME
create_time DATETIME
update_time DATETIME
```

### 8.12 handover_record

```text
id BIGINT PK
appointment_id BIGINT UNIQUE
caregiver_id BIGINT
patient_condition VARCHAR(500)
assisted_items VARCHAR(1000)
attention_items VARCHAR(1000)
handover_at DATETIME
submitted_by BIGINT
create_time DATETIME
update_time DATETIME
```

### 8.13 exception_event

```text
id BIGINT PK
appointment_id BIGINT
reporter_id BIGINT
exception_type VARCHAR(64)
severity VARCHAR(16)
description VARCHAR(1000)
occurred_at DATETIME
attachment_path VARCHAR(512)
status VARCHAR(32)
handler_id BIGINT
handling_note VARCHAR(1000)
resolved_at DATETIME
create_time DATETIME
update_time DATETIME
```

### 8.14 review

```text
id BIGINT PK
appointment_id BIGINT UNIQUE
patient_id BIGINT
submitted_by BIGINT
score INT
comment VARCHAR(500)
create_time DATETIME
```

### 8.15 settlement

```text
id BIGINT PK
settlement_no VARCHAR(32) UNIQUE
appointment_id BIGINT UNIQUE
amount DECIMAL(10,2)
status VARCHAR(32)
payment_method VARCHAR(32)
payment_reference VARCHAR(64)
paid_by BIGINT
paid_at DATETIME
refund_reason VARCHAR(255)
refunded_by BIGINT
refunded_at DATETIME
create_time DATETIME
update_time DATETIME
```

### 8.16 message

```text
id BIGINT PK
user_id BIGINT
title VARCHAR(128)
content VARCHAR(500)
message_type VARCHAR(32)
business_type VARCHAR(32)
business_id BIGINT
is_read TINYINT
create_time DATETIME
```

### 8.17 audit_log

```text
id BIGINT PK
user_id BIGINT
action VARCHAR(64)
business_type VARCHAR(32)
business_id BIGINT
detail VARCHAR(1000)
ip VARCHAR(64)
create_time DATETIME
```

### 8.18 reminder_record

```text
id BIGINT PK
reminder_type VARCHAR(64)
business_id BIGINT
user_id BIGINT
remind_date DATE
create_time DATETIME
UNIQUE(reminder_type, business_id, user_id, remind_date)
```

## 9. API 规范

基础路径为 `/api`。

统一响应：

```json
{
  "code": 200,
  "msg": "success",
  "data": {}
}
```

分页响应：

```json
{
  "records": [],
  "total": 0,
  "page": 1,
  "size": 20,
  "totalPages": 0,
  "hasNext": false
}
```

HTTP 含义：

- `400` 参数或业务规则错误。
- `401` 未登录或 Token 失效。
- `403` 无权限或数据归属不匹配。
- `404` 资源不存在。
- `409` 时间冲突或并发冲突。
- `500` 服务端异常。

### 9.1 认证和用户

```text
POST /api/auth/login
POST /api/auth/change-password
GET  /api/auth/me
GET  /api/profile
PUT  /api/profile
```

### 9.2 患者

```text
GET    /api/patients/page
POST   /api/patients
GET    /api/patients/{id}
PUT    /api/patients/{id}
POST   /api/patients/{id}/guardians
DELETE /api/patients/{id}/guardians/{userId}
```

### 9.3 人员、资质与排班

```text
GET    /api/staff/page
POST   /api/staff
PUT    /api/staff/{id}
POST   /api/staff/{id}/toggle
POST   /api/staff/{id}/qualifications
GET    /api/staff/available?date=&startTime=&endTime=&type=
GET    /api/schedules/page
POST   /api/schedules
PUT    /api/schedules/{id}
DELETE /api/schedules/{id}
```

### 9.4 服务项目

```text
GET    /api/services
POST   /api/services
PUT    /api/services/{id}
POST   /api/services/{id}/toggle
```

### 9.5 预约

```text
POST /api/appointments
GET  /api/appointments/my/page
GET  /api/appointments/admin/page
GET  /api/appointments/{id}
POST /api/appointments/{id}/confirm
POST /api/appointments/{id}/reject
POST /api/appointments/{id}/cancel
POST /api/appointments/{id}/assign
POST /api/appointments/{id}/reassign
```

确认请求：

```json
{
  "therapistId": 10,
  "caregiverId": 20
}
```

### 9.6 服务执行

```text
GET  /api/tasks/my/page
POST /api/appointments/{id}/check-in
POST /api/appointments/{id}/service-record
POST /api/appointments/{id}/handover
POST /api/appointments/{id}/complete
POST /api/appointments/{id}/family-confirm
POST /api/appointments/{id}/family-dispute
```

### 9.7 异常、评价和结算

```text
POST /api/exceptions
GET  /api/exceptions/page
POST /api/exceptions/{id}/handle
POST /api/exceptions/{id}/close
POST /api/appointments/{id}/review
GET  /api/settlements/page
POST /api/settlements/generate/{appointmentId}
POST /api/settlements/{id}/pay
POST /api/settlements/{id}/refund
```

### 9.8 通知、统计和健康检查

```text
GET  /api/messages/page
POST /api/messages/{id}/read
GET  /api/statistics/dashboard
GET  /api/statistics/staff-utilization
GET  /api/statistics/services
GET  /api/health
```

## 10. 时间冲突规则

统一采用半开区间：

```text
已有预约：09:00 <= t < 11:00
新预约：  10:00 <= t < 12:00
判定：重叠
```

新预约从已有预约结束时间开始时不算冲突。

冲突检查范围：

- 同一患者。
- 同一位理疗师。
- 同一位陪护员。
- 人员排班之外的时间。

确认或派单时必须在事务中重新检查冲突，并使用锁定查询或等价的并发控制，避免两个管理员同时占用同一人员。

## 11. 通知与定时任务

每日 08:00 执行：

- 提醒未来 24 小时预约。
- 自动确认超过 72 小时的待家属确认预约。
- 提醒 30 天内到期资质。
- 提醒超过 24 小时未处理的异常。

时区固定为 `Asia/Shanghai`。

## 12. 安全与隐私

- 所有生产接口必须使用 HTTPS。
- JWT 密钥不得写入代码仓库。
- 密码和证件号码在日志中必须脱敏。
- 文件通过鉴权下载接口访问，上传目录不得由 Nginx 直接公开。
- 患者档案只允许相关家属、被分配人员和授权管理员访问。
- 资质证书仅允许本人、机构管理员和系统管理员访问。
- 服务记录和异常附件仅允许相关家属、服务人员和管理员访问。
- 导出文件必须检查角色和学院或机构范围。
- 所有状态变更、派单、退款、权限修改和导出操作写入审计日志。
- 数据库与上传目录每天备份。

## 13. 初始化数据

首次启动仅创建：

- 一个系统管理员。
- 默认服务类型字典。
- 默认异常类型字典。

不得创建演示患者、真实姓名、测试手机号或默认密码用户。

系统管理员首次登录必须修改密码。

## 14. 测试要求

### 14.1 单元测试

至少覆盖：

- JWT 失效和 Token 版本。
- 患者与家属授权。
- 资质有效期。
- 时间重叠判断。
- 排班冲突判断。
- 派单资格校验。
- 预约状态转换。
- 家属确认和 72 小时自动确认。
- 结算金额来自服务项目。
- 最后一名系统管理员保护。

### 14.2 MySQL 集成测试

必须完成一条端到端流程：

```text
创建患者和家属
→ 创建理疗师、陪护员和资质
→ 创建服务项目与排班
→ 家属预约
→ 管理员确认和派单
→ 理疗师签到
→ 提交服务记录和交接
→ 家属确认
→ 生成模拟结算
→ 财务标记支付
```

另需验证：

- 两个预约并发占用同一理疗师时只有一个成功。
- 非授权家属无法查看患者。
- 资质过期人员不能派单。
- 家属无法替其他患者确认。
- 财务不能修改服务记录。

### 14.3 浏览器验收

使用 Playwright 覆盖七种角色登录和主要页面：

- 患者
- 家属
- 理疗师
- 陪护员
- 机构管理员
- 财务
- 系统管理员

验收不得出现 500、页面空白、控制台异常和明显越权按钮。

## 15. 第一版验收标准

系统同时满足以下条件才算第一版完成：

1. 七种角色均可登录并看到正确菜单。
2. 家属可以管理被授权患者并创建预约。
3. 管理员可以确认、拒绝、派单和改派。
4. 系统能阻止患者、理疗师和陪护员的时间冲突。
5. 资质过期人员不能被派单。
6. 理疗师可以签到、填写服务记录和提交完成。
7. 陪护员可以提交交接记录。
8. 家属可以确认、提出异议和评价。
9. 管理员可以处理异常事件。
10. 财务可以生成模拟结算、标记支付和退款。
11. 消息通知能够进入正确角色。
12. 关键操作有审计日志。
13. 页面适配常见桌面和手机浏览器。
14. 生产部署、HTTPS、健康检查和备份可执行。
15. 后端测试、MySQL 集成测试和 Playwright 验收全部通过。

## 16. AI 实施顺序

### 阶段一：基础工程

1. 初始化后端和前端工程。
2. 配置 MySQL、Flyway、统一响应和异常处理。
3. 实现 JWT、登录、角色权限和系统管理员初始化。
4. 生成数据库基础迁移。

### 阶段二：主数据

1. 患者和家属授权。
2. 人员、资质和技能。
3. 服务项目和排班。
4. 系统管理员和机构管理员页面。

### 阶段三：预约和派单

1. 家属预约。
2. 时间冲突检测。
3. 管理员确认、拒绝和派单。
4. 改派记录。
5. 并发占用测试。

### 阶段四：服务执行

1. 理疗师和陪护员任务列表。
2. 签到签退。
3. 服务记录和交接记录。
4. 家属确认、异议和评价。
5. 异常事件。

### 阶段五：结算和统计

1. 模拟结算。
2. 财务支付和退款。
3. 统计、CSV 导出和消息通知。
4. 定时任务与去重提醒。

### 阶段六：验收和部署

1. 单元测试。
2. MySQL 集成测试。
3. Playwright 七角色测试。
4. 前端生产构建。
5. Linux、Nginx、systemd、HTTPS 和备份部署。
6. 输出用户手册、接口说明和部署文档。

## 17. 明确不做的第一版功能

以下功能不得在第一版擅自加入：

- 在线问诊。
- 医疗诊断或处方。
- 药品库存和用药提醒。
- 与医院 HIS、医保或电子病历对接。
- 真实支付和提现。
- 实时 GPS 轨迹追踪。
- 面部识别或健康监测设备接入。
- 多机构 SaaS。
- 公开理疗师抢单市场。
- 机器学习智能派单。

这些功能如需加入，必须另行完成合规评估、数据设计和需求确认。
