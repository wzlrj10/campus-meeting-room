CREATE DATABASE IF NOT EXISTS meeting_room_booking
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_general_ci;

USE meeting_room_booking;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS operation_log;
DROP TABLE IF EXISTS booking_status_log;
DROP TABLE IF EXISTS room_booking;
DROP TABLE IF EXISTS room_equipment;
DROP TABLE IF EXISTS equipment;
DROP TABLE IF EXISTS meeting_room;
DROP TABLE IF EXISTS sys_user;
DROP TABLE IF EXISTS sys_role;

SET FOREIGN_KEY_CHECKS = 1;

CREATE TABLE sys_role (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  role_code VARCHAR(32) NOT NULL UNIQUE COMMENT '角色编码：STUDENT/TEACHER/SYS_ADMIN',
  role_name VARCHAR(32) NOT NULL COMMENT '角色名称',
  remark VARCHAR(255) DEFAULT NULL COMMENT '备注',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB COMMENT='系统角色表';

CREATE TABLE sys_user (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(40) NOT NULL UNIQUE COMMENT '登录账号',
  password_hash VARCHAR(128) NOT NULL COMMENT '加密后的密码',
  real_name VARCHAR(40) NOT NULL COMMENT '真实姓名',
  role_id BIGINT NOT NULL COMMENT '角色ID',
  department VARCHAR(80) NOT NULL COMMENT '院系、班级或部门',
  phone VARCHAR(20) DEFAULT NULL COMMENT '联系电话',
  email VARCHAR(80) DEFAULT NULL COMMENT '邮箱',
  avatar_url VARCHAR(255) DEFAULT NULL COMMENT '头像地址',
  status TINYINT NOT NULL DEFAULT 1 COMMENT '状态：1启用，0禁用',
  deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，1已删除',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_user_role FOREIGN KEY (role_id) REFERENCES sys_role(id),
  INDEX idx_user_role_id (role_id),
  INDEX idx_user_department (department)
) ENGINE=InnoDB COMMENT='系统用户表';

CREATE TABLE meeting_room (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  room_name VARCHAR(80) NOT NULL COMMENT '会议室名称',
  building VARCHAR(60) NOT NULL COMMENT '楼宇',
  floor_no INT NOT NULL COMMENT '楼层',
  capacity INT NOT NULL COMMENT '容纳人数',
  manager_id BIGINT DEFAULT NULL COMMENT '负责人用户ID',
  status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE' COMMENT '状态：AVAILABLE可预约/MAINTENANCE维护/DISABLED停用',
  location VARCHAR(120) DEFAULT NULL COMMENT '具体位置',
  description VARCHAR(255) DEFAULT NULL COMMENT '会议室说明',
  cover_url VARCHAR(255) DEFAULT NULL COMMENT '会议室图片',
  deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，1已删除',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_room_manager FOREIGN KEY (manager_id) REFERENCES sys_user(id),
  INDEX idx_room_building (building),
  INDEX idx_room_status (status),
  INDEX idx_room_capacity (capacity)
) ENGINE=InnoDB COMMENT='会议室表';

CREATE TABLE equipment (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  equipment_name VARCHAR(50) NOT NULL UNIQUE COMMENT '设备名称',
  remark VARCHAR(255) DEFAULT NULL COMMENT '备注',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB COMMENT='设备字典表';

CREATE TABLE room_equipment (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  room_id BIGINT NOT NULL COMMENT '会议室ID',
  equipment_id BIGINT NOT NULL COMMENT '设备ID',
  quantity INT NOT NULL DEFAULT 1 COMMENT '数量',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_room_equipment_room FOREIGN KEY (room_id) REFERENCES meeting_room(id),
  CONSTRAINT fk_room_equipment_equipment FOREIGN KEY (equipment_id) REFERENCES equipment(id),
  UNIQUE KEY uk_room_equipment (room_id, equipment_id),
  INDEX idx_room_equipment_room_id (room_id)
) ENGINE=InnoDB COMMENT='会议室设备关联表';

CREATE TABLE room_booking (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  booking_no VARCHAR(32) NOT NULL UNIQUE COMMENT '预约编号',
  room_id BIGINT NOT NULL COMMENT '会议室ID',
  applicant_id BIGINT NOT NULL COMMENT '申请人ID',
  topic VARCHAR(120) NOT NULL COMMENT '会议主题',
  booking_date DATE NOT NULL COMMENT '预约日期',
  start_time TIME NOT NULL COMMENT '开始时间',
  end_time TIME NOT NULL COMMENT '结束时间',
  attendee_count INT NOT NULL COMMENT '参会人数',
  contact_phone VARCHAR(20) NOT NULL COMMENT '联系人电话',
  purpose VARCHAR(500) NOT NULL COMMENT '用途说明',
  status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '状态：PENDING待审批/APPROVED已通过/REJECTED已驳回/CANCELLED已取消/COMPLETED已完成',
  approver_id BIGINT DEFAULT NULL COMMENT '审批人ID',
  approve_time DATETIME DEFAULT NULL COMMENT '审批时间',
  approve_remark VARCHAR(255) DEFAULT NULL COMMENT '审批备注',
  attachment_url VARCHAR(255) DEFAULT NULL COMMENT '附件地址',
  deleted TINYINT NOT NULL DEFAULT 0 COMMENT '逻辑删除：0未删除，1已删除',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_booking_room FOREIGN KEY (room_id) REFERENCES meeting_room(id),
  CONSTRAINT fk_booking_applicant FOREIGN KEY (applicant_id) REFERENCES sys_user(id),
  CONSTRAINT fk_booking_approver FOREIGN KEY (approver_id) REFERENCES sys_user(id),
  CHECK (start_time < end_time),
  INDEX idx_booking_room_date_time (room_id, booking_date, start_time, end_time),
  INDEX idx_booking_applicant_id (applicant_id),
  INDEX idx_booking_status (status),
  INDEX idx_booking_date (booking_date)
) ENGINE=InnoDB COMMENT='会议室预约表';

CREATE TABLE booking_status_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  booking_id BIGINT NOT NULL COMMENT '预约ID',
  old_status VARCHAR(20) DEFAULT NULL COMMENT '变更前状态',
  new_status VARCHAR(20) NOT NULL COMMENT '变更后状态',
  operator_id BIGINT NOT NULL COMMENT '操作人ID',
  remark VARCHAR(255) DEFAULT NULL COMMENT '变更说明',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_booking_status_log_booking FOREIGN KEY (booking_id) REFERENCES room_booking(id),
  CONSTRAINT fk_booking_status_log_operator FOREIGN KEY (operator_id) REFERENCES sys_user(id),
  INDEX idx_status_log_booking_id (booking_id),
  INDEX idx_status_log_operator_id (operator_id)
) ENGINE=InnoDB COMMENT='预约状态变更日志表';

CREATE TABLE operation_log (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  operator_id BIGINT DEFAULT NULL COMMENT '操作人ID',
  operator_name VARCHAR(40) DEFAULT NULL COMMENT '操作人姓名快照',
  module_name VARCHAR(40) NOT NULL COMMENT '模块名称',
  action_name VARCHAR(80) NOT NULL COMMENT '操作名称',
  request_method VARCHAR(10) DEFAULT NULL COMMENT '请求方式',
  request_uri VARCHAR(255) DEFAULT NULL COMMENT '请求URI',
  request_ip VARCHAR(64) DEFAULT NULL COMMENT '请求IP',
  target_type VARCHAR(80) DEFAULT NULL COMMENT '操作对象类型',
  target_id BIGINT DEFAULT NULL COMMENT '操作对象ID',
  result_status VARCHAR(20) NOT NULL DEFAULT 'SUCCESS' COMMENT '结果：SUCCESS/FAIL',
  error_message VARCHAR(500) DEFAULT NULL COMMENT '异常信息',
  cost_ms INT DEFAULT NULL COMMENT '耗时毫秒',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_operation_log_operator FOREIGN KEY (operator_id) REFERENCES sys_user(id),
  INDEX idx_operation_log_operator_id (operator_id),
  INDEX idx_operation_log_module (module_name),
  INDEX idx_operation_log_create_time (create_time)
) ENGINE=InnoDB COMMENT='系统操作日志表';

INSERT INTO sys_role (id, role_code, role_name, remark) VALUES
  (1, 'STUDENT', '学生', '普通预约用户'),
  (2, 'TEACHER', '教师管理员', '可维护会议室并审批预约'),
  (3, 'SYS_ADMIN', '系统管理员', '拥有系统配置、统计和日志权限');

INSERT INTO sys_user
  (id, username, password_hash, real_name, role_id, department, phone, email, status)
VALUES
  (1, 'student01', SHA2('123456', 256), '林一鸣', 1, '软件技术 24-1 班', '13800001001', 'student01@example.com', 1),
  (2, 'student02', SHA2('123456', 256), '陈若溪', 1, '软件技术 24-1 班', '13800001002', 'student02@example.com', 1),
  (3, 'student03', SHA2('123456', 256), '周嘉宁', 1, '软件技术 24-2 班', '13800001003', 'student03@example.com', 1),
  (4, 'student04', SHA2('123456', 256), '李思远', 1, '软件技术 24-2 班', '13800001004', 'student04@example.com', 1),
  (5, 'student05', SHA2('123456', 256), '王语桐', 1, '计算机应用 24-1 班', '13800001005', 'student05@example.com', 1),
  (6, 'student06', SHA2('123456', 256), '赵明轩', 1, '计算机应用 24-1 班', '13800001006', 'student06@example.com', 1),
  (7, 'student07', SHA2('123456', 256), '许安然', 1, '大数据技术 24-1 班', '13800001007', 'student07@example.com', 1),
  (8, 'student08', SHA2('123456', 256), '孙启航', 1, '大数据技术 24-1 班', '13800001008', 'student08@example.com', 1),
  (9, 'student09', SHA2('123456', 256), '何清越', 1, '人工智能 24-1 班', '13800001009', 'student09@example.com', 1),
  (10, 'student10', SHA2('123456', 256), '郑雨晴', 1, '人工智能 24-1 班', '13800001010', 'student10@example.com', 1),
  (11, 'teacher01', SHA2('123456', 256), '周老师', 2, '信息工程学院', '13900002001', 'teacher01@example.com', 1),
  (12, 'teacher02', SHA2('123456', 256), '李老师', 2, '实验实训中心', '13900002002', 'teacher02@example.com', 1),
  (13, 'teacher03', SHA2('123456', 256), '陈老师', 2, '创新创业中心', '13900002003', 'teacher03@example.com', 1),
  (14, 'teacher04', SHA2('123456', 256), '王老师', 2, '图书信息中心', '13900002004', 'teacher04@example.com', 1),
  (15, 'admin', SHA2('123456', 256), '系统管理员', 3, '信息化办公室', '13900003001', 'admin@example.com', 1);

INSERT INTO equipment (id, equipment_name, remark) VALUES
  (1, '投影仪', '常规教学展示设备'),
  (2, '白板', '书写与讨论'),
  (3, '无线投屏', '支持笔记本或移动端投屏'),
  (4, '音响', '扩声设备'),
  (5, '会议麦克风', '多人会议使用'),
  (6, '视频会议', '远程会议设备'),
  (7, '录播', '可录制会议或答辩'),
  (8, '大屏', '高清大屏展示');

INSERT INTO meeting_room
  (id, room_name, building, floor_no, capacity, manager_id, status, location, description)
VALUES
  (101, '明德楼 A201', '明德楼', 2, 18, 11, 'AVAILABLE', '明德楼二层东侧', '适合班委会议、课程讨论和小型答辩。'),
  (102, '明德楼 A305', '明德楼', 3, 32, 11, 'AVAILABLE', '明德楼三层西侧', '空间较宽，适合社团例会和讲座筹备。'),
  (201, '求是楼 B118', '求是楼', 1, 12, 12, 'MAINTENANCE', '求是楼一层大厅旁', '设备维护中，暂不开放预约。'),
  (302, '双创中心 C302', '双创中心', 3, 48, 13, 'AVAILABLE', '双创中心三层路演区', '适合项目路演、跨校区视频会议和大型评审。'),
  (401, '图文楼 D401', '图文楼', 4, 24, 14, 'AVAILABLE', '图文楼四层南侧', '安静靠窗，适合课题组研讨。'),
  (501, '实训楼 E501', '实训楼', 5, 20, 12, 'AVAILABLE', '实训楼五层', '适合实训小组复盘和项目评审准备。');

INSERT INTO room_equipment (room_id, equipment_id, quantity) VALUES
  (101, 1, 1), (101, 2, 1), (101, 3, 1),
  (102, 1, 1), (102, 4, 1), (102, 5, 2),
  (201, 2, 1),
  (302, 6, 1), (302, 7, 1), (302, 8, 1), (302, 5, 4),
  (401, 1, 1), (401, 2, 1),
  (501, 1, 1), (501, 2, 1), (501, 3, 1);

INSERT INTO room_booking
  (id, booking_no, room_id, applicant_id, topic, booking_date, start_time, end_time, attendee_count, contact_phone, purpose, status, approver_id, approve_time, approve_remark)
VALUES
  (9001, 'BK202606080001', 101, 1, 'Web 实训项目小组讨论', '2026-06-10', '09:00:00', '10:30:00', 6, '13800001001', '讨论会议室预约系统需求与接口设计。', 'APPROVED', 11, '2026-06-08 10:36:00', '请会后整理桌面。'),
  (9002, 'BK202606080002', 102, 2, '班级团日活动筹备', '2026-06-11', '14:00:00', '16:00:00', 18, '13800001002', '确认活动流程和人员分工。', 'PENDING', NULL, NULL, NULL),
  (9003, 'BK202606070003', 302, 11, '校企合作项目评审', '2026-06-12', '10:00:00', '12:00:00', 36, '13900002001', '进行项目阶段汇报与评审。', 'APPROVED', 15, '2026-06-07 16:30:00', '审批通过。'),
  (9004, 'BK202606070004', 401, 3, '课程资料整理', '2026-06-09', '18:30:00', '20:00:00', 8, '13800001003', '整理答辩 PPT 与演示脚本。', 'REJECTED', 11, '2026-06-07 20:33:00', '该时段楼宇闭馆，请重新选择白天时段。');

INSERT INTO booking_status_log
  (booking_id, old_status, new_status, operator_id, remark, create_time)
VALUES
  (9001, NULL, 'PENDING', 1, '提交预约申请', '2026-06-08 10:20:00'),
  (9001, 'PENDING', 'APPROVED', 11, '审批通过，请会后整理桌面。', '2026-06-08 10:36:00'),
  (9002, NULL, 'PENDING', 2, '提交预约申请', '2026-06-08 15:42:00'),
  (9003, NULL, 'PENDING', 11, '提交预约申请', '2026-06-07 16:12:00'),
  (9003, 'PENDING', 'APPROVED', 15, '审批通过。', '2026-06-07 16:30:00'),
  (9004, NULL, 'PENDING', 3, '提交预约申请', '2026-06-07 20:18:00'),
  (9004, 'PENDING', 'REJECTED', 11, '该时段楼宇闭馆。', '2026-06-07 20:33:00');

INSERT INTO operation_log
  (operator_id, operator_name, module_name, action_name, request_method, request_uri, request_ip, target_type, target_id, result_status, cost_ms, create_time)
VALUES
  (1, '林一鸣', '预约管理', '提交预约', 'POST', '/api/bookings', '127.0.0.1', 'room_booking', 9001, 'SUCCESS', 42, '2026-06-08 10:20:00'),
  (11, '周老师', '预约审批', '审批通过', 'PUT', '/api/bookings/9001/status', '127.0.0.1', 'room_booking', 9001, 'SUCCESS', 36, '2026-06-08 10:36:00'),
  (2, '陈若溪', '预约管理', '提交预约', 'POST', '/api/bookings', '127.0.0.1', 'room_booking', 9002, 'SUCCESS', 45, '2026-06-08 15:42:00'),
  (11, '周老师', '预约审批', '驳回预约', 'PUT', '/api/bookings/9004/status', '127.0.0.1', 'room_booking', 9004, 'SUCCESS', 33, '2026-06-07 20:33:00');

CREATE OR REPLACE VIEW v_booking_detail AS
SELECT
  b.id,
  b.booking_no,
  b.topic,
  b.booking_date,
  b.start_time,
  b.end_time,
  b.attendee_count,
  b.status,
  b.purpose,
  b.approve_remark,
  r.room_name,
  r.building,
  r.capacity,
  applicant.real_name AS applicant_name,
  applicant.department AS applicant_department,
  approver.real_name AS approver_name
FROM room_booking b
JOIN meeting_room r ON b.room_id = r.id
JOIN sys_user applicant ON b.applicant_id = applicant.id
LEFT JOIN sys_user approver ON b.approver_id = approver.id
WHERE b.deleted = 0;
