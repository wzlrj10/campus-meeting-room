# 会议室预约管理系统前端

## 技术栈

- Vue 3
- Vite
- Vue Router
- Axios
- Element Plus
- ECharts

## 后端接口

开发环境通过 Vite 代理访问 Spring Boot 后端：

```text
/api -> http://127.0.0.1:8080
/uploads -> http://127.0.0.1:8080
```

登录成功后，前端会保存后端返回的 JWT，并在后续请求中自动添加：

```text
Authorization: Bearer token
```

## 启动顺序

1. 导入数据库：`backend/sql/init_meeting_room.sql`
2. 启动后端：`com.shixun.meetingroom.MeetingRoomApplication` 或 `mvn spring-boot:run`
3. 启动前端：

```powershell
cd frontend
npm install
npm run dev
```

4. 访问：`http://127.0.0.1:5173/`

## 测试账号

所有账号密码均为 `123456`。

| 角色 | 账号 |
|---|---|
| 学生 | `student01` |
| 教师管理员 | `teacher01` |
| 系统管理员 | `admin` |

## 测试与打包

```powershell
npm test
npm run build
```

打包结果在 `dist/` 目录。

## 主要页面

- 登录页
- 工作台
- 会议室预约
- 我的预约
- 预约审批
- 统计与记录
