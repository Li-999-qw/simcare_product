-- Existing MySQL 8 schema. Run once after verifying the two columns are absent.
-- Additive migration; no rows or existing columns are replaced.
ALTER TABLE teaching_group
    ADD COLUMN icon_key VARCHAR(32) NOT NULL DEFAULT 'bone' COMMENT 'Built-in icon key',
    ADD COLUMN icon_image MEDIUMTEXT NULL COMMENT 'Validated, normalized PNG data URL';
-- Verification:
-- SHOW COLUMNS FROM teaching_group WHERE Field IN ('icon_key', 'icon_image');
-- Recovery: if deployment fails, run the previous application; retain these additive columns.
