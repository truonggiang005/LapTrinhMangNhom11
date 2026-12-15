CREATE DATABASE IF NOT EXISTS exam_lite_db_1 CHARACTER SET utf8mb4;
CREATE DATABASE IF NOT EXISTS exam_lite_db_2 CHARACTER SET utf8mb4;
CREATE DATABASE IF NOT EXISTS exam_lite_db_3 CHARACTER SET utf8mb4;
CREATE DATABASE IF NOT EXISTS exam_lite_db_4 CHARACTER SET utf8mb4;

USE exam_lite_db_1;

CREATE TABLE IF NOT EXISTS questions (
  id         VARCHAR(36)  PRIMARY KEY,
  content    TEXT         NOT NULL,
  option_a   VARCHAR(500) NOT NULL,
  option_b   VARCHAR(500) NOT NULL,
  option_c   VARCHAR(500) NOT NULL,
  option_d   VARCHAR(500) NOT NULL,
  correct    CHAR(1)      NOT NULL,
  created_at BIGINT       NOT NULL
) CHARACTER SET utf8mb4;

CREATE TABLE IF NOT EXISTS users (
  username   VARCHAR(50)  PRIMARY KEY,
  password   VARCHAR(255) NOT NULL,
  full_name  VARCHAR(100) NOT NULL,
  role       VARCHAR(20)  NOT NULL
) CHARACTER SET utf8mb4;

CREATE TABLE IF NOT EXISTS attempts (
  id           VARCHAR(36)  PRIMARY KEY,
  username     VARCHAR(50)  NOT NULL,
  full_name    VARCHAR(100) NOT NULL,
  score        DOUBLE       NOT NULL,
  correct_cnt  INT          NOT NULL,
  total_cnt    INT          NOT NULL,
  duration_sec INT          NOT NULL,
  submitted_at BIGINT       NOT NULL,
  detail_json  MEDIUMTEXT   NOT NULL
) CHARACTER SET utf8mb4;

INSERT IGNORE INTO users (username, password, full_name, role) VALUES
  ('gv1', '123456', 'Giáo Viên A', 'TEACHER'),
  ('sv1', '123456', 'Lưu Trường Giang', 'STUDENT'),
  ('sv2', '123456', 'Hoàng Mạnh Huy', 'STUDENT');
