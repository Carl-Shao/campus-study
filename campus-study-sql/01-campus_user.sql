-- 校园自习室座位预约系统 MySQL 8.0 / InnoDB / utf8mb4
SET NAMES utf8mb4;
SET time_zone = '+08:00';

-- ============================================================
-- 1. user 服务：账号、信用分、黑名单、违约扣分、通知 outbox
--    登录用 JWT，无 sessions 表
-- ============================================================
CREATE DATABASE IF NOT EXISTS campus_user
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE campus_user;

CREATE TABLE IF NOT EXISTS accounts (
  id            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  username      VARCHAR(64)  NOT NULL COMMENT '用户名',
  password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码哈希',
  role          ENUM('STUDENT','ADMIN') NOT NULL DEFAULT 'STUDENT' COMMENT '角色',
  credit        INT          NOT NULL DEFAULT 100 COMMENT '信用分，满分100',
  consecutive_no_shows INT   NOT NULL DEFAULT 0 COMMENT '连续违约次数，成功签到清零',
  blocked       TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '是否拉黑 1是 0否',
  blocked_until DATETIME     NULL COMMENT '拉黑截止时间，NULL表示未拉黑或永久',
  created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_accounts_username (username),
  KEY idx_accounts_role_blocked (role, blocked),
  CONSTRAINT chk_accounts_credit CHECK (credit BETWEEN 0 AND 100)
) ENGINE=InnoDB COMMENT='账号表';

CREATE TABLE IF NOT EXISTS penalties (
  event_key  VARCHAR(128) NOT NULL COMMENT '违约事件幂等键，如 booking-{id}-PENALTY',
  user_id    BIGINT       NOT NULL COMMENT '被扣分用户',
  points     INT          NOT NULL DEFAULT 10 COMMENT '扣除分数',
  reason     VARCHAR(255) NOT NULL DEFAULT '超时未签到' COMMENT '扣分原因',
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (event_key),
  KEY idx_penalties_user (user_id, created_at)
) ENGINE=InnoDB COMMENT='违约扣分记录，event_key 保证同一违约只扣一次';

CREATE TABLE IF NOT EXISTS account_events (
  event_key  VARCHAR(128) NOT NULL COMMENT '信用事件幂等键',
  user_id    BIGINT       NOT NULL COMMENT '用户ID',
  booking_id BIGINT       NULL COMMENT '关联预约ID',
  slot       BIGINT       NULL COMMENT '预约时段 Unix 秒',
  kind       ENUM('CHECK_IN','NO_SHOW') NOT NULL COMMENT '成功签到或超时违约',
  points     INT          NOT NULL DEFAULT 0 COMMENT '本次事件实际扣分',
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (event_key),
  KEY idx_account_events_user_slot (user_id, slot, booking_id, event_key)
) ENGINE=InnoDB COMMENT='账号信用事件账本，按预约时段重算连续违约';

CREATE TABLE IF NOT EXISTS pending_notice (
  event_key  VARCHAR(128) NOT NULL COMMENT '通知事件幂等键',
  user_id    BIGINT       NOT NULL COMMENT '接收用户',
  kind       VARCHAR(32)  NOT NULL COMMENT '通知类型，如 BLACKLISTED',
  message    VARCHAR(500) NOT NULL COMMENT '通知内容',
  retry_count INT         NOT NULL DEFAULT 0 COMMENT '投递重试次数',
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (event_key),
  KEY idx_pending_notice_user (user_id)
) ENGINE=InnoDB COMMENT='通知 outbox，投递成功后删除';
