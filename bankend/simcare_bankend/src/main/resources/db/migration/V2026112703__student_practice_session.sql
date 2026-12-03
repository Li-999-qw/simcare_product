CREATE TABLE IF NOT EXISTS student_practice_session (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 student_id BIGINT NOT NULL,
 case_id BIGINT NOT NULL,
 case_owner_id BIGINT NOT NULL,
 practice_id BIGINT NULL,
 attempt_key VARCHAR(36) NOT NULL,
 case_snapshot LONGTEXT NOT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'IN_PROGRESS',
 create_user_id BIGINT NOT NULL,
 is_delete TINYINT NOT NULL DEFAULT 0,
 create_time DATETIME NOT NULL,
 update_time DATETIME NOT NULL,
 UNIQUE KEY uk_student_practice_key(attempt_key),
 KEY idx_student_practice_case(student_id,case_id,status,is_delete,id),
 KEY idx_student_practice_result(practice_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
