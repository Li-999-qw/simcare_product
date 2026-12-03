-- 第四阶段独立保存，不修改前三阶段记录。
CREATE TABLE IF NOT EXISTS practice_stage_four_summary (
 id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
 practice_id BIGINT UNSIGNED NOT NULL COMMENT '本次练习/考试ID',
 process_id BIGINT UNSIGNED NOT NULL COMMENT '场景阶段ID',
 stage_index INT NOT NULL COMMENT '第四阶段为3',
 stage_name VARCHAR(100) NOT NULL,
 condition_text TEXT NOT NULL, submission_hash VARCHAR(64) NOT NULL,
 is_delete TINYINT UNSIGNED NOT NULL DEFAULT 0,
 create_time DATETIME NOT NULL COMMENT 'Java写入北京时间',
 update_time DATETIME NOT NULL COMMENT 'Java写入北京时间',
 UNIQUE KEY uk_summary_stage(practice_id,stage_index),
 CONSTRAINT fk_four_summary_practice FOREIGN KEY(practice_id) REFERENCES case_practice(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='出院情况及幂等提交摘要';
CREATE TABLE IF NOT EXISTS practice_stage_four_diagnosis (
 id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
 practice_id BIGINT UNSIGNED NOT NULL COMMENT '本次练习/考试ID',
 process_id BIGINT UNSIGNED NOT NULL COMMENT '场景阶段ID',
 stage_index INT NOT NULL COMMENT '第四阶段为3',
 stage_name VARCHAR(100) NOT NULL,
 diagnoses JSON NOT NULL, confirmed TINYINT UNSIGNED NOT NULL,
 is_delete TINYINT UNSIGNED NOT NULL DEFAULT 0,
 create_time DATETIME NOT NULL COMMENT 'Java写入北京时间',
 update_time DATETIME NOT NULL COMMENT 'Java写入北京时间',
 UNIQUE KEY uk_diagnosis_stage(practice_id,stage_index),
 CONSTRAINT fk_four_diagnosis_practice FOREIGN KEY(practice_id) REFERENCES case_practice(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='出院诊断及核对状态';
CREATE TABLE IF NOT EXISTS practice_stage_four_orders (
 id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
 practice_id BIGINT UNSIGNED NOT NULL COMMENT '本次练习/考试ID',
 process_id BIGINT UNSIGNED NOT NULL COMMENT '场景阶段ID',
 stage_index INT NOT NULL COMMENT '第四阶段为3',
 stage_name VARCHAR(100) NOT NULL,
 `orders` JSON NOT NULL,
 is_delete TINYINT UNSIGNED NOT NULL DEFAULT 0,
 create_time DATETIME NOT NULL COMMENT 'Java写入北京时间',
 update_time DATETIME NOT NULL COMMENT 'Java写入北京时间',
 UNIQUE KEY uk_orders_stage(practice_id,stage_index),
 CONSTRAINT fk_four_orders_practice FOREIGN KEY(practice_id) REFERENCES case_practice(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='出院用药含继续调整新增停用状态';
CREATE TABLE IF NOT EXISTS practice_stage_four_followup (
 id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
 practice_id BIGINT UNSIGNED NOT NULL COMMENT '本次练习/考试ID',
 process_id BIGINT UNSIGNED NOT NULL COMMENT '场景阶段ID',
 stage_index INT NOT NULL COMMENT '第四阶段为3',
 stage_name VARCHAR(100) NOT NULL,
 plans JSON NOT NULL,
 is_delete TINYINT UNSIGNED NOT NULL DEFAULT 0,
 create_time DATETIME NOT NULL COMMENT 'Java写入北京时间',
 update_time DATETIME NOT NULL COMMENT 'Java写入北京时间',
 UNIQUE KEY uk_followup_stage(practice_id,stage_index),
 CONSTRAINT fk_four_followup_practice FOREIGN KEY(practice_id) REFERENCES case_practice(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='随访与待回报结果跟进计划';
CREATE TABLE IF NOT EXISTS practice_stage_four_education (
 id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
 practice_id BIGINT UNSIGNED NOT NULL COMMENT '本次练习/考试ID',
 process_id BIGINT UNSIGNED NOT NULL COMMENT '场景阶段ID',
 stage_index INT NOT NULL COMMENT '第四阶段为3',
 stage_name VARCHAR(100) NOT NULL,
 diet TEXT NOT NULL,activity TEXT NOT NULL,monitoring TEXT NOT NULL,care TEXT NOT NULL,warning TEXT NOT NULL,understanding TEXT NOT NULL,
 is_delete TINYINT UNSIGNED NOT NULL DEFAULT 0,
 create_time DATETIME NOT NULL COMMENT 'Java写入北京时间',
 update_time DATETIME NOT NULL COMMENT 'Java写入北京时间',
 UNIQUE KEY uk_education_stage(practice_id,stage_index),
 CONSTRAINT fk_four_education_practice FOREIGN KEY(practice_id) REFERENCES case_practice(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='出院健康教育及理解确认';
CREATE TABLE IF NOT EXISTS practice_stage_four_dialogue (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY COMMENT '问答记录ID',
  practice_id BIGINT UNSIGNED NOT NULL COMMENT '所属练习',
  process_id BIGINT UNSIGNED NOT NULL COMMENT '场景阶段ID',
  stage_index INT NOT NULL COMMENT '阶段序号，从0开始',
  create_user_id BIGINT UNSIGNED NOT NULL COMMENT '问诊用户ID',
  turn_number INT UNSIGNED NOT NULL COMMENT '本阶段问答顺序，从1开始',
  question TEXT NOT NULL COMMENT '用户提问',
  answer TEXT NOT NULL COMMENT '患者回答',
  is_delete TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  create_time DATETIME NOT NULL COMMENT '创建时间（北京时间）',
  update_time DATETIME NOT NULL COMMENT '更新时间（北京时间）',
  UNIQUE KEY uk_dialogue_turn(practice_id,stage_index,turn_number),
  CONSTRAINT fk_four_dialogue_practice FOREIGN KEY(practice_id) REFERENCES case_practice(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='练习问诊对话，一问一答一行';

CREATE TABLE IF NOT EXISTS practice_stage_four_score_job (
 id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
 practice_id BIGINT UNSIGNED NOT NULL COMMENT '本次练习/考试ID，关联case_practice',
 process_id BIGINT UNSIGNED NOT NULL COMMENT '阶段ID',
 stage_index INT NOT NULL,
 user_id BIGINT UNSIGNED NOT NULL,
 case_id BIGINT UNSIGNED NOT NULL,
 case_version INT NOT NULL,
 snapshot_json JSON NOT NULL COMMENT '提交时评分规则与操作证据快照',
 status VARCHAR(16) NOT NULL COMMENT 'PENDING/RUNNING/SUCCEEDED/FAILED',
 attempt_count INT UNSIGNED NOT NULL DEFAULT 0,
 lease_token VARCHAR(36) NULL,
 lease_until DATETIME NULL,
 next_attempt_at DATETIME NOT NULL,
 error_code VARCHAR(80) NULL,
 is_delete TINYINT UNSIGNED NOT NULL DEFAULT 0,
 create_time DATETIME NOT NULL,
 update_time DATETIME NOT NULL,
 UNIQUE KEY uk_score_job_stage(practice_id,stage_index),
 KEY idx_score_job_pending(status,is_delete,next_attempt_at),
 CONSTRAINT fk_four_score_job_practice FOREIGN KEY(practice_id) REFERENCES case_practice(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='阶段后台评分任务';
CREATE TABLE IF NOT EXISTS practice_stage_four_score_result (
 id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
 practice_id BIGINT UNSIGNED NOT NULL COMMENT '本次练习/考试ID，关联case_practice',
 process_id BIGINT UNSIGNED NOT NULL COMMENT '阶段ID',
 stage_index INT NOT NULL,
 score_item_id BIGINT UNSIGNED NOT NULL COMMENT '评分项ID，关联case_design_score_item',
 job_id BIGINT UNSIGNED NOT NULL,
 score_name VARCHAR(200) NOT NULL COMMENT '评分项名称快照',
 dimension VARCHAR(50) NULL,
 score DECIMAL(6,2) NOT NULL,
 max_score DECIMAL(6,2) NOT NULL,
 reason TEXT NOT NULL,
 evidence_ids JSON NOT NULL,
 is_delete TINYINT UNSIGNED NOT NULL DEFAULT 0,
 create_time DATETIME NOT NULL,
 update_time DATETIME NOT NULL,
 UNIQUE KEY uk_practice_stage_score(practice_id,stage_index,score_item_id),
 CONSTRAINT fk_four_score_result_practice FOREIGN KEY(practice_id) REFERENCES case_practice(id),
 CONSTRAINT fk_four_score_result_item FOREIGN KEY(score_item_id) REFERENCES case_design_score_item(id),
 CONSTRAINT fk_four_score_result_job FOREIGN KEY(job_id) REFERENCES practice_stage_four_score_job(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='阶段逐项评分结果';
