DROP TABLE IF EXISTS operation_log;
DROP TABLE IF EXISTS booking_status_log;
DROP TABLE IF EXISTS room_booking;
DROP TABLE IF EXISTS meeting_room;
DROP TABLE IF EXISTS sys_user;

CREATE TABLE sys_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(40) NOT NULL UNIQUE,
    password_hash VARCHAR(128) NOT NULL,
    real_name VARCHAR(40) NOT NULL,
    role_id BIGINT NOT NULL,
    department VARCHAR(80) NOT NULL,
    phone VARCHAR(20),
    email VARCHAR(80),
    avatar_url VARCHAR(255),
    status TINYINT NOT NULL DEFAULT 1,
    deleted TINYINT NOT NULL DEFAULT 0,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE meeting_room (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    room_name VARCHAR(80) NOT NULL,
    building VARCHAR(60) NOT NULL,
    floor_no INTEGER NOT NULL,
    capacity INTEGER NOT NULL,
    manager_id BIGINT,
    status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
    location VARCHAR(120),
    description VARCHAR(255),
    cover_url VARCHAR(255),
    deleted TINYINT NOT NULL DEFAULT 0,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_test_room_manager FOREIGN KEY (manager_id) REFERENCES sys_user(id)
);

CREATE TABLE room_booking (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_no VARCHAR(32) NOT NULL UNIQUE,
    room_id BIGINT NOT NULL,
    applicant_id BIGINT NOT NULL,
    topic VARCHAR(120) NOT NULL,
    booking_date DATE NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    attendee_count INTEGER NOT NULL,
    contact_phone VARCHAR(20) NOT NULL,
    purpose VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    approver_id BIGINT,
    approve_time TIMESTAMP,
    approve_remark VARCHAR(255),
    attachment_url VARCHAR(255),
    deleted TINYINT NOT NULL DEFAULT 0,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_test_booking_room FOREIGN KEY (room_id) REFERENCES meeting_room(id),
    CONSTRAINT fk_test_booking_applicant FOREIGN KEY (applicant_id) REFERENCES sys_user(id),
    CONSTRAINT fk_test_booking_approver FOREIGN KEY (approver_id) REFERENCES sys_user(id),
    CONSTRAINT chk_test_booking_interval CHECK (start_time < end_time)
);

CREATE INDEX idx_test_booking_room_date_time
    ON room_booking (room_id, booking_date, start_time, end_time);
CREATE INDEX idx_test_booking_status ON room_booking (status);

CREATE TABLE booking_status_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_id BIGINT NOT NULL,
    old_status VARCHAR(20),
    new_status VARCHAR(20) NOT NULL,
    operator_id BIGINT NOT NULL,
    remark VARCHAR(255),
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_test_status_log_booking FOREIGN KEY (booking_id) REFERENCES room_booking(id),
    CONSTRAINT fk_test_status_log_operator FOREIGN KEY (operator_id) REFERENCES sys_user(id)
);

CREATE TABLE operation_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    operator_id BIGINT,
    operator_name VARCHAR(40),
    module_name VARCHAR(40) NOT NULL,
    action_name VARCHAR(80) NOT NULL,
    request_method VARCHAR(10),
    request_uri VARCHAR(255),
    request_ip VARCHAR(64),
    target_type VARCHAR(80),
    target_id BIGINT,
    result_status VARCHAR(20) NOT NULL DEFAULT 'SUCCESS',
    error_message VARCHAR(500),
    cost_ms INTEGER,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_test_operation_log_operator FOREIGN KEY (operator_id) REFERENCES sys_user(id)
);
