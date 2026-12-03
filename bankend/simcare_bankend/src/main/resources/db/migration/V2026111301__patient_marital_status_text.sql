-- Preserve the full original marital/family description; apply before deploying the new DTO.
ALTER TABLE case_design_patient_info MODIFY COLUMN patient_marita_status TEXT NULL COMMENT '婚姻状况及家庭描述';
-- Verify with SHOW FULL COLUMNS FROM case_design_patient_info LIKE 'patient_marita_status';
-- Do not shrink back to VARCHAR(30) while any stored value exceeds 30 characters.
