DROP TABLE IF EXISTS claims;
DROP TABLE IF EXISTS delivery;
DROP TABLE IF EXISTS bookings;
DROP TABLE IF EXISTS booking_sequence;

CREATE TABLE bookings (
  id BIGINT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  seat_id BIGINT NOT NULL,
  slot BIGINT NOT NULL,
  state VARCHAR(20) NOT NULL DEFAULT 'RESERVED',
  checked_at BIGINT NULL,
  left_at BIGINT NULL,
  deadline BIGINT NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE claims (
  booking_id BIGINT PRIMARY KEY,
  seat_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  slot BIGINT NOT NULL,
  CONSTRAINT uk_claims_seat_slot UNIQUE (seat_id, slot),
  CONSTRAINT uk_claims_user_slot UNIQUE (user_id, slot)
);

CREATE TABLE delivery (
  event_key VARCHAR(128) PRIMARY KEY,
  user_id BIGINT NOT NULL,
  kind VARCHAR(32) NOT NULL,
  message VARCHAR(500) NOT NULL,
  booking_id BIGINT NULL,
  slot BIGINT NULL,
  retry_count INT NOT NULL DEFAULT 0,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE booking_sequence (
  id INT PRIMARY KEY,
  current_id BIGINT NOT NULL
);

INSERT INTO booking_sequence(id, current_id) VALUES (1, 0);
