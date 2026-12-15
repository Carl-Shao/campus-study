-- 校园自习室座位预约系统 MySQL 8.0 / InnoDB / utf8mb4
SET NAMES utf8mb4;
SET time_zone = '+08:00';

-- ============================================================
-- 4. notification 服务：站内通知
-- ============================================================
CREATE DATABASE IF NOT EXISTS campus_notification
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE campus_notification;

CREATE TABLE IF NOT EXISTS notices (
  event_key  VARCHAR(128) NOT NULL COMMENT '通知事件幂等键，防重复投递',
  user_id    BIGINT       NOT NULL COMMENT '接收用户',
  kind       VARCHAR(32)  NOT NULL COMMENT '通知类型',
  message    VARCHAR(500) NOT NULL COMMENT '通知内容',
  is_read    TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否已读',
  read_at    DATETIME     NULL COMMENT '阅读时间',
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (event_key),
  KEY idx_notices_user_read (user_id, is_read, created_at)
) ENGINE=InnoDB COMMENT='站内通知表';
