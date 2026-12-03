CREATE TABLE IF NOT EXISTS practice_dialogue (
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
  CONSTRAINT fk_dialogue_practice FOREIGN KEY(practice_id) REFERENCES case_practice(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='练习问诊对话，一问一答一行';
