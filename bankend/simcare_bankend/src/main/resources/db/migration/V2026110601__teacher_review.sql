ALTER TABLE sys_user
 ADD review_status ENUM('EXEMPT','PENDING','APPROVED','REJECTED') NOT NULL DEFAULT 'EXEMPT' COMMENT '注册审核状态',
 ADD reviewed_by BIGINT NULL COMMENT '审核管理员ID',
 ADD reviewed_at DATETIME NULL COMMENT '审核时间',
 ADD INDEX idx_user_review (permission_id,review_status,is_delete,create_time,id);
