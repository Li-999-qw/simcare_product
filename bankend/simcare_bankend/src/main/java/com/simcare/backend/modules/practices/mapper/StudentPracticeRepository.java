package com.simcare.backend.modules.practices.mapper;
import java.util.*;
import java.time.LocalDateTime;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import com.simcare.backend.platform.web.ApiException;
@Repository
public class StudentPracticeRepository {
 private final JdbcTemplate db;
 public StudentPracticeRepository(JdbcTemplate db){this.db=db;}
 private static final String ACCESS=" FROM case_desing_info c JOIN sys_user u ON u.id=c.create_user_id AND u.is_delete=0 AND u.permission_id=200 WHERE c.is_delete=0 AND c.is_public=1 AND EXISTS(SELECT 1 FROM teaching_group g JOIN teaching_group_student s ON s.teaching_group_id=g.id AND s.is_delete=0 WHERE g.teaching_group_user_id=c.create_user_id AND g.is_delete=0 AND s.student_id=?)";
 public Map<String,Object> list(long student,String keyword,int page,int size){
  String q="%"+keyword.replace("!","!!").replace("%","!%").replace("_","!_")+"%";
  String where=ACCESS+" AND c.case_name LIKE ? ESCAPE '!'";Map<String,Object> r=new LinkedHashMap<>();
  r.put("items",db.queryForList("SELECT CAST(c.id AS CHAR) id,c.case_name name,c.associate_project subject,c.case_overview overview,u.nick_name teacherName,c.over_image_url cover"+where+" ORDER BY c.update_time DESC,c.id DESC LIMIT ? OFFSET ?",student,q,size,(page-1L)*size));
  r.put("total",db.queryForObject("SELECT COUNT(*)"+where,Long.class,student,q));r.put("page",page);r.put("size",size);return r;
 }
 public Map<String,Object> allowed(long student,long caseId){List<Map<String,Object>> r=db.queryForList("SELECT c.id,c.create_user_id,c.over_image_url cover"+ACCESS+" AND c.id=?",student,caseId);if(r.isEmpty())throw new ApiException(404,"PRACTICE_CASE_NOT_FOUND","案例未发布或不属于您所在教学组的教师");return r.get(0);}
 public void lockStudent(long student){db.queryForObject("SELECT id FROM sys_user WHERE id=? AND is_delete=0 FOR UPDATE",Long.class,student);}
 public Map<String,Object> latest(long student,long caseId){List<Map<String,Object>> r=db.queryForList("SELECT id FROM student_practice_session WHERE student_id=? AND case_id=? AND status='IN_PROGRESS' AND is_delete=0 ORDER BY id DESC LIMIT 1",student,caseId);return r.isEmpty()?null:r.get(0);}
 public Map<String,Object> session(long student,long id,boolean lock){List<Map<String,Object>> r=db.queryForList("SELECT a.*,COALESCE(p.next_stage,0) next_stage FROM student_practice_session a LEFT JOIN case_practice p ON p.id=a.practice_id AND p.is_delete=0 WHERE a.id=? AND a.student_id=? AND a.is_delete=0"+(lock?" FOR UPDATE":""),id,student);if(r.isEmpty())throw new ApiException(404,"PRACTICE_SESSION_NOT_FOUND","练习记录不存在");return r.get(0);}
 public long start(long student,long caseId,long owner,String snapshot,String key,LocalDateTime now){db.update("INSERT INTO student_practice_session(student_id,case_id,case_owner_id,case_snapshot,attempt_key,create_user_id,create_time,update_time) VALUES(?,?,?,?,?,?,?,?)",student,caseId,owner,snapshot,key,student,now,now);return db.queryForObject("SELECT id FROM student_practice_session WHERE attempt_key=?",Long.class,key);}
 public void submitted(long id,long practice,boolean complete,LocalDateTime now){db.update("UPDATE student_practice_session SET practice_id=?,status=?,update_time=? WHERE id=? AND is_delete=0",practice,complete?"COMPLETED":"IN_PROGRESS",now,id);}
}
