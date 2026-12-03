CREATE TABLE IF NOT EXISTS case_practice (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  create_user_id BIGINT UNSIGNED NOT NULL,
  case_id BIGINT UNSIGNED NOT NULL,
  attempt_key VARCHAR(36) NOT NULL,
  case_version INT NOT NULL,
  next_stage INT NOT NULL DEFAULT 0,
  stage_count INT NOT NULL,
  is_delete TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  create_time DATETIME NOT NULL COMMENT '创建时间（北京时间）',
  update_time DATETIME NOT NULL COMMENT '更新时间（北京时间）',
  UNIQUE KEY uk_practice_attempt(create_user_id,attempt_key),
  KEY idx_practice_case(case_id,is_delete),
  CONSTRAINT fk_practice_case FOREIGN KEY(case_id) REFERENCES case_desing_info(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='案例练习';
CREATE TABLE IF NOT EXISTS practice_history (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  practice_id BIGINT UNSIGNED NOT NULL,
  process_id BIGINT UNSIGNED NOT NULL,
  stage_index INT NOT NULL,
  stage_name VARCHAR(100) NOT NULL,
  `general_info` TEXT NOT NULL,
  `complaint` TEXT NOT NULL,
  `illness_history` TEXT NOT NULL,
  `past_history` TEXT NOT NULL,
  `allergy_history` TEXT NOT NULL,
  `personal_history` TEXT NOT NULL,
  `family_history` TEXT NOT NULL,
  `marital_history` TEXT NOT NULL,
  `information` TEXT NOT NULL,
  `submission_hash` VARCHAR(64) NOT NULL,
  is_delete TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  create_time DATETIME NOT NULL COMMENT '创建时间（北京时间）',
  update_time DATETIME NOT NULL COMMENT '更新时间（北京时间）',
  UNIQUE KEY uk_history_stage(practice_id,stage_index),
  CONSTRAINT fk_history_practice FOREIGN KEY(practice_id) REFERENCES case_practice(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='练习阶段history记录';
CREATE TABLE IF NOT EXISTS practice_examination (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  practice_id BIGINT UNSIGNED NOT NULL,
  process_id BIGINT UNSIGNED NOT NULL,
  stage_index INT NOT NULL,
  stage_name VARCHAR(100) NOT NULL,
  `batches` JSON NOT NULL,
  is_delete TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  create_time DATETIME NOT NULL COMMENT '创建时间（北京时间）',
  update_time DATETIME NOT NULL COMMENT '更新时间（北京时间）',
  UNIQUE KEY uk_examination_stage(practice_id,stage_index),
  CONSTRAINT fk_examination_practice FOREIGN KEY(practice_id) REFERENCES case_practice(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='练习阶段examination记录';
CREATE TABLE IF NOT EXISTS practice_auxiliary (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  practice_id BIGINT UNSIGNED NOT NULL,
  process_id BIGINT UNSIGNED NOT NULL,
  stage_index INT NOT NULL,
  stage_name VARCHAR(100) NOT NULL,
  `reports` JSON NOT NULL,
  `conclusion` TEXT NOT NULL,
  is_delete TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  create_time DATETIME NOT NULL COMMENT '创建时间（北京时间）',
  update_time DATETIME NOT NULL COMMENT '更新时间（北京时间）',
  UNIQUE KEY uk_auxiliary_stage(practice_id,stage_index),
  CONSTRAINT fk_auxiliary_practice FOREIGN KEY(practice_id) REFERENCES case_practice(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='练习阶段auxiliary记录';
CREATE TABLE IF NOT EXISTS practice_diagnosis (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  practice_id BIGINT UNSIGNED NOT NULL,
  process_id BIGINT UNSIGNED NOT NULL,
  stage_index INT NOT NULL,
  stage_name VARCHAR(100) NOT NULL,
  `diagnosis` TEXT NOT NULL,
  `evidence` TEXT NOT NULL,
  `differential` TEXT NOT NULL,
  `plan` TEXT NOT NULL,
  is_delete TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  create_time DATETIME NOT NULL COMMENT '创建时间（北京时间）',
  update_time DATETIME NOT NULL COMMENT '更新时间（北京时间）',
  UNIQUE KEY uk_diagnosis_stage(practice_id,stage_index),
  CONSTRAINT fk_diagnosis_practice FOREIGN KEY(practice_id) REFERENCES case_practice(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='练习阶段diagnosis记录';
CREATE TABLE IF NOT EXISTS practice_orders (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,
  practice_id BIGINT UNSIGNED NOT NULL,
  process_id BIGINT UNSIGNED NOT NULL,
  stage_index INT NOT NULL,
  stage_name VARCHAR(100) NOT NULL,
  `orders` JSON NOT NULL,
  is_delete TINYINT UNSIGNED NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  create_time DATETIME NOT NULL COMMENT '创建时间（北京时间）',
  update_time DATETIME NOT NULL COMMENT '更新时间（北京时间）',
  UNIQUE KEY uk_orders_stage(practice_id,stage_index),
  CONSTRAINT fk_orders_practice FOREIGN KEY(practice_id) REFERENCES case_practice(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='练习阶段orders记录';
