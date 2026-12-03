ALTER TABLE case_design_score_item ADD COLUMN safety_critical TINYINT(1) NOT NULL DEFAULT 0 COMMENT '患者安全关键项：0否，1是';
