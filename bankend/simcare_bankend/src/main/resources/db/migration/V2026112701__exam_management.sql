CREATE TABLE IF NOT EXISTS exam_info (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 exam_name VARCHAR(100) NOT NULL,
 teaching_group_id BIGINT NOT NULL,
 case_id BIGINT NOT NULL,
 end_date DATE NOT NULL,
 duration_minutes INT NOT NULL,
 create_user_id BIGINT NOT NULL,
 is_delete TINYINT NOT NULL DEFAULT 0,
 create_time DATETIME NOT NULL,
 update_time DATETIME NOT NULL,
 INDEX idx_exam_owner (create_user_id,is_delete,create_time,id),
 INDEX idx_exam_group (teaching_group_id),
 INDEX idx_exam_case (case_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='考试管理';
