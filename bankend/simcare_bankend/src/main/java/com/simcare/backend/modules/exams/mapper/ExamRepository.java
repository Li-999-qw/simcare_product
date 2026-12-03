package com.simcare.backend.modules.exams.mapper;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import com.simcare.backend.modules.exams.dto.ExamRequest;
import com.simcare.backend.platform.time.BeijingTime;
@Repository
public class ExamRepository {
 private final JdbcTemplate db;
 public ExamRepository(JdbcTemplate db){this.db=db;}
 public Map<String,Object> list(long owner,String keyword,int page,int size){
  String term="%"+keyword.replace("!","!!").replace("%","!%").replace("_","!_")+"%";
  String where=" FROM exam_info e LEFT JOIN teaching_group g ON g.id=e.teaching_group_id LEFT JOIN case_desing_info c ON c.id=e.case_id WHERE e.create_user_id=? AND e.is_delete=0 AND e.exam_name LIKE ? ESCAPE '!'";
  Map<String,Object> r=new LinkedHashMap<>();
  r.put("items",db.queryForList("SELECT CAST(e.id AS CHAR) id,e.exam_name name,CAST(e.teaching_group_id AS CHAR) groupId,CAST(e.case_id AS CHAR) caseId,g.teaching_group_name groupName,c.case_name caseName,DATE_FORMAT(e.end_date,'%Y-%m-%d') endDate,e.duration_minutes duration,(SELECT COUNT(DISTINCT a.student_id) FROM exam_attempt a JOIN sys_user u ON u.id=a.student_id AND u.is_delete=0 AND u.permission_id=100 WHERE a.exam_id=e.id AND a.is_delete=0 AND a.status='COMPLETED') completedCount,(SELECT COUNT(*) FROM sys_user u WHERE u.is_delete=0 AND u.permission_id=100 AND (EXISTS(SELECT 1 FROM teaching_group_student s WHERE s.student_id=u.id AND s.teaching_group_id=e.teaching_group_id AND s.is_delete=0) OR EXISTS(SELECT 1 FROM exam_attempt a WHERE a.student_id=u.id AND a.exam_id=e.id AND a.is_delete=0))) participantCount"+where+" ORDER BY e.create_time DESC,e.id DESC LIMIT ? OFFSET ?",owner,term,size,(page-1L)*size));
  r.put("total",db.queryForObject("SELECT COUNT(*)"+where,Long.class,owner,term));return r;
 }
 public List<Map<String,Object>> options(long owner,boolean group,String keyword){
  String term="%"+keyword.replace("!","!!").replace("%","!%").replace("_","!_")+"%";
  return db.queryForList(group?"SELECT CAST(id AS CHAR) id,teaching_group_name name FROM teaching_group WHERE teaching_group_user_id=? AND is_delete=0 AND teaching_group_name LIKE ? ESCAPE '!' ORDER BY id DESC LIMIT 100":"SELECT CAST(id AS CHAR) id,case_name name,is_public published FROM case_desing_info WHERE create_user_id=? AND is_delete=0 AND case_name LIKE ? ESCAPE '!' ORDER BY id DESC LIMIT 100",owner,term);
 }
 public boolean ownedBinding(long owner,long id,boolean group){return !db.queryForList(group?"SELECT id FROM teaching_group WHERE id=? AND teaching_group_user_id=? AND is_delete=0 FOR UPDATE":"SELECT id FROM case_desing_info WHERE id=? AND create_user_id=? AND is_delete=0 FOR UPDATE",id,owner).isEmpty();}
 public Map<String,Object> lock(long owner,long id){
  List<Map<String,Object>> rows=db.queryForList("SELECT teaching_group_id,case_id FROM exam_info WHERE id=? AND create_user_id=? AND is_delete=0 FOR UPDATE",id,owner);
  return rows.isEmpty()?null:rows.get(0);
 }
 public boolean hasAttempts(long id){return !db.queryForList("SELECT id FROM exam_attempt WHERE exam_id=? AND is_delete=0 LIMIT 1 FOR UPDATE",id).isEmpty();}
 public void insert(long owner,ExamRequest r){db.update("INSERT INTO exam_info(exam_name,teaching_group_id,case_id,end_date,duration_minutes,create_user_id,create_time,update_time) VALUES(?,?,?,?,?,?,?,?)",r.name.trim(),r.groupId,r.caseId,r.endDate,r.duration,owner,BeijingTime.now(),BeijingTime.now());}
 public int update(long owner,long id,ExamRequest r){return db.update("UPDATE exam_info SET exam_name=?,teaching_group_id=?,case_id=?,end_date=?,duration_minutes=?,update_time=? WHERE id=? AND create_user_id=? AND is_delete=0",r.name.trim(),r.groupId,r.caseId,r.endDate,r.duration,BeijingTime.now(),id,owner);}
 public int delete(long owner,long id){return db.update("UPDATE exam_info SET is_delete=1,update_time=? WHERE id=? AND create_user_id=? AND is_delete=0",BeijingTime.now(),id,owner);}
}
