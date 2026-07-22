# 会议室预约管理系统数据库设计

## 设计目标

数据库围绕校园会议室预约流程设计，支持用户登录、角色权限、会议室资源维护、预约申请、管理员审批、状态追踪、操作日志和统计分析。表结构适合 SpringBoot + MyBatis-Plus 直接映射，也满足实训要求中的 3 张以上关联表、分页查询、模糊查询、角色权限和高级功能扩展。

## 核心表

| 表名 | 中文名 | 作用 |
|---|---|---|
| `sys_role` | 系统角色表 | 定义学生、教师管理员、系统管理员 |
| `sys_user` | 系统用户表 | 存储登录账号、密码摘要、姓名、部门、角色 |
| `meeting_room` | 会议室表 | 存储会议室名称、楼宇、容量、状态、负责人 |
| `equipment` | 设备字典表 | 定义投影仪、白板、无线投屏等设备 |
| `room_equipment` | 会议室设备关联表 | 维护会议室和设备的多对多关系 |
| `room_booking` | 会议室预约表 | 存储预约申请、预约时段、审批状态 |
| `booking_status_log` | 预约状态变更日志表 | 记录预约从提交到审批、取消、完成的状态变化 |
| `operation_log` | 系统操作日志表 | 用于 AOP 操作日志落库 |

## 用户初始化

初始化脚本中包含：

- 10 名学生：`student01` 至 `student10`
- 4 名教师管理员：`teacher01` 至 `teacher04`
- 1 名系统管理员：`admin`
- 所有账号初始密码均为 `123456`

密码当前使用 MySQL `SHA2('123456', 256)` 生成，方便初始化。后端正式开发时可以改为 BCrypt，只需要保持 `password_hash` 字段不变。

## 主要关系

```mermaid
erDiagram
  sys_role ||--o{ sys_user : has
  sys_user ||--o{ meeting_room : manages
  meeting_room ||--o{ room_equipment : owns
  equipment ||--o{ room_equipment : belongs_to
  sys_user ||--o{ room_booking : applies
  meeting_room ||--o{ room_booking : booked_by
  sys_user ||--o{ room_booking : approves
  room_booking ||--o{ booking_status_log : records
  sys_user ||--o{ booking_status_log : operates
  sys_user ||--o{ operation_log : writes
```

## 预约冲突检测建议

后端新增预约前，建议查询同一会议室、同一天、状态为 `PENDING` 或 `APPROVED` 的预约是否存在时间重叠。

```sql
SELECT COUNT(*) AS conflict_count
FROM room_booking
WHERE room_id = #{roomId}
  AND booking_date = #{bookingDate}
  AND status IN ('PENDING', 'APPROVED')
  AND deleted = 0
  AND start_time < #{endTime}
  AND end_time > #{startTime};
```

如果 `conflict_count > 0`，说明存在冲突，后端应返回“该时段已有预约或待审批申请”。

## 常用查询

会议室分页和模糊查询：

```sql
SELECT *
FROM meeting_room
WHERE deleted = 0
  AND (room_name LIKE CONCAT('%', #{keyword}, '%')
       OR building LIKE CONCAT('%', #{keyword}, '%'))
ORDER BY create_time DESC;
```

我的预约列表：

```sql
SELECT *
FROM v_booking_detail
WHERE applicant_name LIKE CONCAT('%', #{keyword}, '%')
   OR topic LIKE CONCAT('%', #{keyword}, '%')
   OR room_name LIKE CONCAT('%', #{keyword}, '%')
ORDER BY booking_date DESC, start_time DESC;
```

管理员审批列表：

```sql
SELECT *
FROM v_booking_detail
WHERE status = 'PENDING'
ORDER BY booking_date ASC, start_time ASC;
```

会议室使用次数统计：

```sql
SELECT r.room_name, COUNT(b.id) AS booking_count
FROM meeting_room r
LEFT JOIN room_booking b
  ON r.id = b.room_id
 AND b.status = 'APPROVED'
 AND b.deleted = 0
WHERE r.deleted = 0
GROUP BY r.id, r.room_name
ORDER BY booking_count DESC;
```

## 后端实体类建议

建议实体类命名：

- `SysRole`
- `SysUser`
- `MeetingRoom`
- `Equipment`
- `RoomEquipment`
- `RoomBooking`
- `BookingStatusLog`
- `OperationLog`

MyBatis-Plus 可以直接使用 `deleted` 字段做逻辑删除，使用 `create_time`、`update_time` 做自动填充。
