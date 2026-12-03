ALTER TABLE sys_score ADD COLUMN png_url VARCHAR(1024) NULL COMMENT '一级评分项图标地址';
UPDATE sys_score SET png_url='/icons/cases/stethoscope.svg' WHERE score_type='问诊' AND is_delete=0;
UPDATE sys_score SET png_url='/icons/cases/person.svg' WHERE score_type='查体' AND is_delete=0;
UPDATE sys_score SET png_url='/icons/cases/microscope.svg' WHERE score_type='辅助检查' AND is_delete=0;
UPDATE sys_score SET png_url='/icons/cases/clipboard.svg' WHERE score_type='诊断与鉴别' AND is_delete=0;
UPDATE sys_score SET png_url='/icons/cases/capsule.svg' WHERE score_type='用药与处置' AND is_delete=0;
UPDATE sys_score SET png_url='/icons/cases/chat.svg' WHERE score_type='沟通记录交接' AND is_delete=0;
UPDATE sys_score SET png_url='/icons/cases/shield.svg' WHERE score_type='患者安全' AND is_delete=0;
