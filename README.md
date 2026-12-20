# 校园会议室预约管理系统

基于 Spring Boot + Vue 3 的前后端分离校园会议室预约系统，适用于 Web 应用系统开发实训、期末项目或综合案例演示。

系统围绕会议室查询、空闲时段、预约申请、审批流转、记录查询、密码管理和统计概览展开，支持学生、老师和系统管理员三类角色。

## 核心功能

- **登录与权限**：JWT 登录认证，按角色展示功能入口
- **会议室预约**：筛选会议室、查看空闲时段、提交预约并检测时间冲突
- **我的预约**：查看个人记录、筛选状态、取消待审批或已通过预约
- **预约审批**：老师/管理员查看详情、通过或驳回并填写原因
- **账号管理**：修改本人密码；老师可维护学生密码，管理员可维护学生与老师密码
- **统计概览**：工作台指标、会议室使用次数与预约状态分布图表

## 技术栈

| 层级 | 技术 |
|---|---|
| 后端 | JDK 17、Spring Boot 3.2.5、Maven、MyBatis-Plus、MySQL、JWT、Knife4j |
| 前端 | Vue 3、Vite、Vue Router、Axios、Element Plus、ECharts |
| 测试 | 后端 `mvn test`（JUnit + H2）、前端 `node --test` |

## 运行环境

| 环境 | 推荐版本 |
|---|---|
| JDK | 17 |
| Maven | 3.6+ |
| MySQL | 5.7+ / 8.0 |
| Node.js | 18+ |
| npm | 9+ |

后端必须使用 JDK 17。若 Maven 绑定到 JDK 8，可能出现 `无效的标记: --release`。

## 项目结构

```text
.
├─ backend/                 Spring Boot 后端
│  ├─ sql/                  数据库初始化脚本与设计说明
│  └─ src/main/             业务代码与 application.yml
├─ frontend/                Vue 3 前端
│  ├─ src/                  页面、组件、路由、请求与样式
│  └─ test/                 前端契约与工具测试
├─ docs/                    设计与实施文档
├─ PRODUCT.md               产品说明
├─ DESIGN.md                前端设计说明
└─ README.md                项目说明
```

## 快速开始

请按顺序启动：先 MySQL，再后端，最后前端。后端未启动时，前端可打开，但业务数据会请求失败。

### 1. 初始化数据库

在 MySQL 中执行：

```text
backend/sql/init_meeting_room.sql
```

执行后会创建数据库 `meeting_room_booking`，并写入角色、用户、会议室和测试预约数据。

### 2. 配置数据库连接

后端默认配置位于 `backend/src/main/resources/application.yml`：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/meeting_room_booking?...
    username: ${MYSQL_USERNAME:root}
    password: ${MYSQL_PASSWORD:123456}
```

如果你的本机 MySQL 密码不是 `123456`，请修改配置或使用环境变量覆盖：

```powershell
$env:MYSQL_USERNAME="root"
$env:MYSQL_PASSWORD="你的MySQL密码"
```

### 3. 启动后端

```powershell
cd backend
mvn spring-boot:run
```

启动成功后：

- 后端地址：`http://127.0.0.1:8080`
- 接口文档：`http://127.0.0.1:8080/doc.html`

也可在 IDEA 中打开 `backend`，使用 JDK 17 运行：

```text
com.shixun.meetingroom.MeetingRoomApplication
```

### 4. 启动前端

另开终端：

```powershell
cd frontend
npm install
npm run dev
```

访问：`http://127.0.0.1:5173`

开发环境代理：

```text
/api     -> http://127.0.0.1:8080
/uploads -> http://127.0.0.1:8080
```

## 体验账号

初始化脚本中的测试账号密码统一为：

```text
123456
```

| 身份 | 账号 | 密码 |
|---|---|---|
| 学生 | `student01` | `123456` |
| 老师 | `teacher01` | `123456` |
| 系统管理员 | `admin` | `123456` |

另有 `student01` 至 `student10`、`teacher01` 至 `teacher04` 可用于完整联调。

## 测试与构建

### 后端

```powershell
cd backend
mvn clean test
mvn -DskipTests package
```

生成的 jar 位于 `backend/target/`。

### 前端

```powershell
cd frontend
npm test
npm run build
```

构建结果位于 `frontend/dist/`。

当前基线：后端 41 项测试通过，前端 19 项测试通过。

## 主要接口

| 功能 | 方法 | 路径 |
|---|---|---|
| 登录 | POST | `/api/auth/login` |
| 当前用户 | GET | `/api/auth/me` |
| 会议室分页 | GET | `/api/rooms` |
| 空闲时段 | GET | `/api/rooms/{id}/availability` |
| 提交预约 | POST | `/api/bookings` |
| 我的预约 | GET | `/api/bookings/mine` |
| 取消预约 | DELETE | `/api/bookings/{id}` |
| 全部预约 | GET | `/api/admin/bookings` |
| 审批预约 | PUT | `/api/admin/bookings/{id}/status` |
| 工作台概览 | GET | `/api/dashboard` |
| 图表统计 | GET | `/api/reports` |

登录后请求头需携带：

```text
Authorization: Bearer <token>
```

## 常见问题

### 登录提示服务器错误

优先查看后端控制台。若数据库连接失败，请检查 `application.yml` 中的账号密码，或用环境变量覆盖。

### Maven 提示 `无效的标记: --release`

Maven 当前使用的是 JDK 8，请切换到 JDK 17：

```powershell
$env:JAVA_HOME="你的JDK17路径"
$env:Path="$env:JAVA_HOME\bin;$env:Path"
```

### 前端无法请求后端

1. 后端已启动在 `http://127.0.0.1:8080`
2. 前端使用 `npm run dev` 启动
3. `frontend/vite.config.js` 中 `/api` 代理地址正确

### 预约提交失败

可能原因：

- 会议室处于维护或停用状态
- 参会人数超过容量
- 开始时间晚于或等于结束时间
- 同一会议室同一日期时段已有待审批或已通过预约

## 主要文档

- [PRODUCT.md](PRODUCT.md)：产品说明
- [DESIGN.md](DESIGN.md)：前端设计说明
- [backend/sql/DATABASE_DESIGN.md](backend/sql/DATABASE_DESIGN.md)：数据库设计

## 项目状态

当前已完成：

- 数据库初始化脚本与后端接口
- JWT 登录、角色权限与预约冲突检测
- 会议室查询、空闲时段、审批与记录查询
- 账号密码管理、工作台与报表
- 前端桌面视觉重构与响应式基础
- 前后端自动化测试与生产构建验证

## 许可证

本项目中由项目作者拥有授权权利的代码和文档采用 [MIT + NO CLAUDE（MITNC-1.0）](LICENSE)。第三方依赖和材料沿用各自的许可。
