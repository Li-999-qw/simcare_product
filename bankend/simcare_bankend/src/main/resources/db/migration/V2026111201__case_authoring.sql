-- Compatibility migration for the existing table names. Apply once before deploying.
ALTER TABLE case_desing_info ADD COLUMN case_type VARCHAR(20) NULL COMMENT 'INTERNAL/SURGERY/OBGYN/PEDIATRICS/EMERGENCY/OTHER', ADD COLUMN version INT NOT NULL DEFAULT 0 COMMENT 'Optimistic locking version', ADD INDEX idx_case_owner_active_created(create_user_id,is_delete,create_time,id);
ALTER TABLE case_design_score_item ADD COLUMN case_id BIGINT UNSIGNED NULL COMMENT 'Owning case - legacy rows remain unassigned', ADD INDEX idx_case_score_active(case_id,is_delete), ADD CONSTRAINT fk_case_score_owner FOREIGN KEY(case_id) REFERENCES case_desing_info(id) ON DELETE RESTRICT;
CREATE INDEX idx_case_body_active ON body_item_value(case_id,is_delete);
