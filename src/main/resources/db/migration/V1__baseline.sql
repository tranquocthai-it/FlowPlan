-- ARCH-09: schema ban đầu, đúng như code tạo bảng trước khi có Flyway (CREATE TABLE IF NOT EXISTS).
-- Database cũ đã có các bảng này được Flyway đánh mốc ở phiên bản 1 (baselineOnMigrate), không chạy lại file này.
-- Viết theo SQL chung để chạy được cả PostgreSQL lẫn MySQL.

CREATE TABLE fp_users (
    id VARCHAR(64) PRIMARY KEY,
    email VARCHAR(190) UNIQUE NOT NULL,
    full_name VARCHAR(160) NOT NULL,
    password_hash VARCHAR(512) NOT NULL,
    avatar_color VARCHAR(32) NOT NULL,
    created_at VARCHAR(64) NOT NULL,
    personal_photo TEXT,
    photo_caption VARCHAR(160)
);

CREATE TABLE fp_calendars (
    user_id VARCHAR(64) NOT NULL,
    id VARCHAR(64) NOT NULL,
    sort_order INT NOT NULL,
    payload TEXT NOT NULL,
    PRIMARY KEY (user_id, id)
);

CREATE TABLE fp_items (
    user_id VARCHAR(64) NOT NULL,
    id VARCHAR(64) NOT NULL,
    calendar_id VARCHAR(64) NOT NULL,
    start_date VARCHAR(16) NOT NULL,
    payload TEXT NOT NULL,
    PRIMARY KEY (user_id, id)
);
