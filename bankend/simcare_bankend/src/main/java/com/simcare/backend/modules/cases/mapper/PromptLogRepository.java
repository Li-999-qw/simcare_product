package com.simcare.backend.modules.cases.mapper;

import com.simcare.backend.platform.time.BeijingTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class PromptLogRepository {
    private final JdbcTemplate db;
    public PromptLogRepository(JdbcTemplate db) { this.db=db; }
    public long start(long userId,String prompt) {
        Long type=db.queryForObject("SELECT id FROM log_promot_type WHERE id=1 AND is_delete=0",Long.class);
        long id=UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE;
        java.time.LocalDateTime now=BeijingTime.now();
        db.update("INSERT INTO log_promot(id,promot_type_id,promot_content,user_id,note,is_delete,create_time,update_time) VALUES(?,?,?,?,?,0,?,?)",id,type,prompt,userId,"GENERATING",now,now);
        return id;
    }
    @org.springframework.transaction.annotation.Transactional
    public long startConversation(long userId,String prompt) {
        java.time.LocalDateTime now=BeijingTime.now();
        db.update("INSERT IGNORE INTO log_promot_type(id,promot_type,note,is_delete,create_time,update_time) VALUES(2026112001,'患者问诊练习','第一阶段患者角色对话',0,?,?)",now,now);
        Long type=db.queryForObject("SELECT id FROM log_promot_type WHERE id=2026112001 AND promot_type='患者问诊练习' AND is_delete=0",Long.class);
        long id=UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE;
        db.update("INSERT INTO log_promot(id,promot_type_id,promot_content,user_id,note,is_delete,create_time,update_time) VALUES(?,?,?,?,?,0,?,?)",id,type,prompt,userId,"GENERATING",now,now);
        return id;
    }
    @org.springframework.transaction.annotation.Transactional
    public long startEvaluation(long userId,String prompt) {
        java.time.LocalDateTime now=BeijingTime.now();
        db.update("INSERT IGNORE INTO log_promot_type(id,promot_type,note,is_delete,create_time,update_time) VALUES(2026112403,'阶段实时评价','根据当前阶段评分项与用户操作证据评分',0,?,?)",now,now);
        Long type=db.queryForObject("SELECT id FROM log_promot_type WHERE id=2026112403 AND promot_type='阶段实时评价' AND is_delete=0",Long.class);
        long id=UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE;
        db.update("INSERT INTO log_promot(id,promot_type_id,promot_content,user_id,note,is_delete,create_time,update_time) VALUES(?,?,?,?,?,0,?,?)",id,type,prompt,userId,"GENERATING",now,now);
        return id;
    }
    public void response(long id,String response) {
        db.update("UPDATE log_promot SET model_reply=?,update_time=? WHERE id=? AND is_delete=0",response,BeijingTime.now(),id);
    }
    @org.springframework.transaction.annotation.Transactional
    public long startIntervention(long userId,String prompt) {
        java.time.LocalDateTime now=BeijingTime.now();
        db.update("INSERT IGNORE INTO log_promot_type(id,promot_type,note,is_delete,create_time,update_time) VALUES(2026112405,'介入治疗患者沟通','第二阶段患者主导病情与治疗交流',0,?,?)",now,now);
        Long type=db.queryForObject("SELECT id FROM log_promot_type WHERE id=2026112405 AND promot_type='介入治疗患者沟通' AND is_delete=0",Long.class);
        long id=UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE;
        db.update("INSERT INTO log_promot(id,promot_type_id,promot_content,user_id,note,is_delete,create_time,update_time) VALUES(?,?,?,?,?,0,?,?)",id,type,prompt,userId,"GENERATING",now,now);return id;
    }
    @org.springframework.transaction.annotation.Transactional
    public long startDischarge(long userId,String prompt) {
        java.time.LocalDateTime now=BeijingTime.now();
        db.update("INSERT IGNORE INTO log_promot_type(id,promot_type,note,is_delete,create_time,update_time) VALUES(2026112502,'出院指导患者沟通','第四阶段出院交代与理解确认',0,?,?)",now,now);
        Long type=db.queryForObject("SELECT id FROM log_promot_type WHERE id=2026112502 AND promot_type='出院指导患者沟通' AND is_delete=0",Long.class);
        long id=UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE;
        db.update("INSERT INTO log_promot(id,promot_type_id,promot_content,user_id,note,is_delete,create_time,update_time) VALUES(?,?,?,?,?,0,?,?)",id,type,prompt,userId,"GENERATING",now,now);return id;
    }
    public void finish(long id,String status) {
        db.update("UPDATE log_promot SET note=?,update_time=? WHERE id=? AND is_delete=0",status,BeijingTime.now(),id);
    }
}
