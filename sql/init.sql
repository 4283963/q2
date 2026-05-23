-- 鱼缸水质监控系统数据库脚本 (MySQL 8.x)
-- 在使用 application-mysql 配置时，可手动执行本脚本初始化数据库与表

CREATE DATABASE IF NOT EXISTS aquarium
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE aquarium;

CREATE TABLE IF NOT EXISTS t_alarm (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    sensor_id VARCHAR(32) NOT NULL,
    sensor_name VARCHAR(64),
    metric_value DOUBLE NOT NULL,
    threshold_desc VARCHAR(128),
    level VARCHAR(16),
    message VARCHAR(255),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_alarm_created_at (created_at),
    INDEX idx_alarm_sensor (sensor_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS t_control_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    action VARCHAR(32) NOT NULL,
    operator VARCHAR(64),
    status VARCHAR(16),
    remark VARCHAR(255),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_ctrl_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
