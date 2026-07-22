# 会议室预约管理系统后端

## 技术栈

- JDK 17
- Spring Boot 3.2.5
- Maven
- MyBatis-Plus
- MySQL 5.7+ / 8.0
- JWT
- Knife4j / OpenAPI
- AOP 操作日志

## 启动前准备

1. 在 MySQL 中执行：

```text
sql/init_meeting_room.sql
```

2. 确认数据库连接配置：

默认配置位于 `src/main/resources/application.yml`。

```yaml
spring:
  datasource:
    username: ${MYSQL_USERNAME:root}
    password: ${MYSQL_PASSWORD:123456}
```

也可以使用环境变量覆盖：

```powershell
$env:MYSQL_USERNAME="root"
$env:MYSQL_PASSWORD="你的MySQL密码"
```

## IDEA 使用方式

1. 用 IDEA 打开 `backend` 文件夹。
2. Project SDK 选择 JDK 17。
3. Maven 重新加载 `pom.xml`。
4. 运行 `com.shixun.meetingroom.MeetingRoomApplication`。

## Maven 命令

如果 Maven 默认绑定了 JDK 8，请先将 `JAVA_HOME` 指向 JDK 17：

```powershell
$env:JAVA_HOME="你的JDK17路径"
$env:Path="$env:JAVA_HOME\bin;$env:Path"
mvn clean test
mvn spring-boot:run
```

## 接口文档

启动后访问：

- Knife4j: `http://127.0.0.1:8080/doc.html`
- OpenAPI JSON: `http://127.0.0.1:8080/v3/api-docs`

## 测试账号

所有账号初始密码均为 `123456`。

| 角色 | 账号 |
|---|---|
| 学生 | `student01` 至 `student10` |
| 教师管理员 | `teacher01` 至 `teacher04` |
| 系统管理员 | `admin` |

## 核心接口

| 功能 | 方法 | 路径 |
|---|---|---|
| 登录 | POST | `/api/auth/login` |
| 注册 | POST | `/api/auth/register` |
| 当前用户 | GET | `/api/auth/me` |
| 会议室分页 | GET | `/api/rooms` |
| 会议室详情 | GET | `/api/rooms/{id}` |
| 空闲时段 | GET | `/api/rooms/{id}/availability` |
| 提交预约 | POST | `/api/bookings` |
| 我的预约 | GET | `/api/bookings/mine` |
| 取消预约 | DELETE | `/api/bookings/{id}` |
| 管理员查询预约 | GET | `/api/admin/bookings` |
| 审批预约 | PUT | `/api/admin/bookings/{id}/status` |
| 工作台概览 | GET | `/api/dashboard` |
| 图表统计 | GET | `/api/reports` |
| 文件上传 | POST | `/api/files/upload` |

需要登录的接口在请求头中添加：

```text
Authorization: Bearer 登录返回的token
```
