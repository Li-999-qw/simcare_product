CREATE TABLE IF NOT EXISTS exam_manual_review (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 exam_id BIGINT NOT NULL,
 attempt_id BIGINT NOT NULL,
 student_id BIGINT NOT NULL,
 total_score DECIMAL(12,2) NOT NULL,
 version INT NOT NULL DEFAULT 1,
 create_user_id BIGINT NOT NULL,
 is_delete TINYINT NOT NULL DEFAULT 0,
 create_time DATETIME NOT NULL,
 update_time DATETIME NOT NULL,
 UNIQUE KEY uk_manual_attempt(attempt_id),
 INDEX idx_manual_exam(exam_id,is_delete)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教师自主评分提交';
CREATE TABLE IF NOT EXISTS exam_manual_score (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 review_id BIGINT NOT NULL,
 stage_index INT NOT NULL,
 score_item_id BIGINT NOT NULL,
 score DECIMAL(10,2) NOT NULL,
 max_score DECIMAL(10,2) NOT NULL,
 remark VARCHAR(2000) NOT NULL DEFAULT '',
 create_user_id BIGINT NOT NULL,
 is_delete TINYINT NOT NULL DEFAULT 0,
 create_time DATETIME NOT NULL,
 update_time DATETIME NOT NULL,
 UNIQUE KEY uk_manual_item(review_id,stage_index,score_item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='教师逐项评分';
