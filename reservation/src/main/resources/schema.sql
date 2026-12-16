-- 校园自习室座位预约系统 MySQL 8.0 / InnoDB / utf8mb4
SET NAMES utf8mb4;
SET time_zone = '+08:00';

-- ============================================================
-- 3. reservation 服务：预约、时段占用、超时释放配置、通知 outbox
--    slot 为整点时段的 Unix 秒，如 2026-12-16 10:00 的时间戳
-- ============================================================
CREATE DATABASE IF NOT EXISTS campus_reservation
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE campus_reservation;

CREATE TABLE IF NOT EXISTS bookings (
  id         BIGINT      NOT NULL COMMENT '预约ID，应用层生成',
  user_id    BIGINT      NOT NULL COMMENT '预约学生',
  seat_id    BIGINT      NOT NULL COMMENT '座位ID，跨库引用 campus_seat.seats',
  slot       BIGINT      NOT NULL COMMENT '整点时段 Unix 秒',
  state      ENUM('RESERVED','CHECKED_IN','CANCELLED','EXPIRED','COMPLETED')
             NOT NULL DEFAULT 'RESERVED'
             COMMENT '已预约/已签到/已取消/超时释放/已完成',
  checked_at BIGINT      NULL COMMENT '签到时间 Unix 秒',
  left_at    BIGINT      NULL COMMENT '离座时间 Unix 秒',
  deadline   BIGINT      NOT NULL COMMENT '签到截止时间 Unix 秒，超时自动释放',
  created_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_bookings_user (user_id, slot),
  KEY idx_bookings_seat_slot (seat_id, slot),
  KEY idx_bookings_due (state, deadline),
  KEY idx_bookings_slot_state (slot, state)
) ENGINE=InnoDB COMMENT='预约表';

CREATE TABLE IF NOT EXISTS claims (
  booking_id BIGINT NOT NULL COMMENT '预约ID',
  seat_id    BIGINT NOT NULL COMMENT '座位ID',
  user_id    BIGINT NOT NULL COMMENT '学生ID',
  slot       BIGINT NOT NULL COMMENT '整点时段 Unix 秒',
  PRIMARY KEY (booking_id),
  UNIQUE KEY uk_claims_seat_slot (seat_id, slot),
  UNIQUE KEY uk_claims_user_slot (user_id, slot)
) ENGINE=InnoDB COMMENT='时段占用表，唯一约束防并发抢座，取消/超时时删除';

CREATE TABLE IF NOT EXISTS booking_config (
  id              INT NOT NULL PRIMARY KEY COMMENT '固定为1，单行配置',
  grace_seconds   INT NOT NULL DEFAULT 900 COMMENT '签到宽限秒数，默认15分钟',
  open_hour       INT NOT NULL DEFAULT 7 COMMENT '可预约起始小时',
  close_hour      INT NOT NULL DEFAULT 22 COMMENT '可预约结束小时',
  advance_days    INT NOT NULL DEFAULT 7 COMMENT '可提前预约天数',
  credit_deduct   INT NOT NULL DEFAULT 10 COMMENT '每次违约扣分',
  blacklist_credit INT NOT NULL DEFAULT 60 COMMENT '信用分低于此值拉黑',
  blacklist_days  INT NOT NULL DEFAULT 7 COMMENT '拉黑天数',
  updated_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT chk_config_grace CHECK (grace_seconds BETWEEN 60 AND 3600)
) ENGINE=InnoDB COMMENT='预约规则配置，管理员可改，满足超时自动释放配置要求';
INSERT IGNORE INTO booking_config (id) VALUES (1);

CREATE TABLE IF NOT EXISTS delivery (
  event_key  VARCHAR(128) NOT NULL COMMENT '通知事件幂等键',
  user_id    BIGINT       NOT NULL COMMENT '接收用户',
  kind       VARCHAR(32)  NOT NULL COMMENT 'RESERVED/EXPIRED/PENALTY/CHECK_IN 等',
  message    VARCHAR(500) NOT NULL COMMENT '通知内容',
  booking_id BIGINT       NULL COMMENT '关联预约ID',
  slot       BIGINT       NULL COMMENT '预约时段 Unix 秒',
  retry_count INT         NOT NULL DEFAULT 0 COMMENT '投递重试次数',
  created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (event_key),
  KEY idx_delivery_user (user_id)
) ENGINE=InnoDB COMMENT='通知 outbox，投递成功后删除';

-- 热力图/使用率统计视图：按时段统计占用座位数
CREATE OR REPLACE VIEW v_slot_usage AS
SELECT slot,
       COUNT(*) AS occupied_seats,
       SUM(state = 'CHECKED_IN') AS checked_in_seats,
       SUM(state = 'EXPIRED') AS expired_seats
FROM bookings
WHERE state IN ('RESERVED','CHECKED_IN','EXPIRED','COMPLETED')
GROUP BY slot;

CREATE TABLE IF NOT EXISTS booking_sequence(id INT PRIMARY KEY,current_id BIGINT NOT NULL) ENGINE=InnoDB;
INSERT INTO booking_sequence SELECT 1,COALESCE(MAX(id),0) FROM bookings ON DUPLICATE KEY UPDATE current_id=GREATEST(current_id,VALUES(current_id));
