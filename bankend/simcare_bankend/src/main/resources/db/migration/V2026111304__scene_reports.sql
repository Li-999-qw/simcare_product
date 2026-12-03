-- Existing reports without a scene remain untouched. Each report belongs to one scene.
ALTER TABLE check_report ADD COLUMN process_id BIGINT UNSIGNED NULL COMMENT '所属案例场景ID',
  ADD COLUMN sort_number INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '场景内报告顺序',
  ADD KEY idx_check_scene_active(process_id,is_delete),
  ADD CONSTRAINT fk_check_scene FOREIGN KEY(process_id) REFERENCES case_desgin_process(id);
ALTER TABLE test_report ADD COLUMN process_id BIGINT UNSIGNED NULL COMMENT '所属案例场景ID',
  ADD COLUMN sort_number INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '场景内报告顺序',
  ADD KEY idx_test_scene_active(process_id,is_delete),
  ADD CONSTRAINT fk_test_scene FOREIGN KEY(process_id) REFERENCES case_desgin_process(id);

ALTER TABLE check_image_series ADD COLUMN sort_number INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '序列显示顺序';
ALTER TABLE test_item ADD COLUMN sort_number INT UNSIGNED NOT NULL DEFAULT 0 COMMENT '检验项显示顺序';
