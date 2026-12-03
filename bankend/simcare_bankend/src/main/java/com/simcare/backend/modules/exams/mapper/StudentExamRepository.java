package com.simcare.backend.modules.exams.mapper;

import java.util.*;
import java.time.LocalDateTime;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import com.simcare.backend.platform.web.ApiException;

@Repository
public class StudentExamRepository {
 private final JdbcTemplate db;
 public StudentExamRepository(JdbcTemplate db){this.db=db;}
 private static final String ACCESS=" FROM exam_info e JOIN teaching_group g ON g.id=e.teaching_group_id AND g.is_delete=0 AND g.teaching_group_user_id=e.create_user_id JOIN case_desing_info c ON c.id=e.case_id AND c.is_delete=0 AND c.create_user_id=e.create_user_id JOIN sys_user u ON u.id=e.create_user_id AND u.is_delete=0 WHERE e.is_delete=0 AND EXISTS(SELECT 1 FROM teaching_group_student s WHERE s.teaching_group_id=g.id AND s.student_id=? AND s.is_delete=0)";
 public Map<String,Object> list(long student,String keyword,int page,int size){return list(student,keyword,page,size,"");}
 public Map<String,Object> list(long student,String keyword,int page,int size,String status){
  LocalDateTime now=com.simcare.backend.platform.time.BeijingTime.now();
  String term="%"+keyword.replace("!","!!").replace("%","!%").replace("_","!_")+"%";
  String joined=ACCESS.replace(" WHERE e.is_delete", " LEFT JOIN exam_attempt a ON a.exam_id=e.id AND a.student_id=? AND a.is_delete=0 WHERE e.is_delete");
  String source="SELECT CAST(e.id AS CHAR) id,e.exam_name name,CAST(e.case_id AS CHAR) caseId,c.case_name caseName,g.teaching_group_name groupName,u.nick_name teacherName,DATE_FORMAT(e.create_time,'%Y-%m-%d') publishedDate,DATE_FORMAT(e.end_date,'%Y-%m-%d') endDate,a.practice_id practiceId,e.duration_minutes duration,e.create_time sortTime,COALESCE(a.deadline_at,DATE_ADD(e.end_date,INTERVAL 1 DAY)) deadline,CASE WHEN a.status='COMPLETED' THEN 'COMPLETED' WHEN (a.id IS NULL AND e.end_date<?) OR a.deadline_at<=? THEN 'EXPIRED' WHEN a.id IS NOT NULL THEN 'IN_PROGRESS' ELSE 'AVAILABLE' END status"+joined;
  Object[] base={now.toLocalDate(),now,student,student};
  String filter=" FROM ("+source+") x WHERE (name LIKE ? ESCAPE '!' OR caseName LIKE ? ESCAPE '!') AND (?='' OR status=?)";
  List<Object> args=new ArrayList<>(Arrays.asList(base));args.add(term);args.add(term);args.add(status);args.add(status);
  Map<String,Object> result=new LinkedHashMap<>();
  result.put("total",db.queryForObject("SELECT COUNT(*)"+filter,Long.class,args.toArray()));
  args.add(size);args.add((page-1L)*size);
  List<Map<String,Object>> items=db.queryForList("SELECT id,name,caseId,caseName,groupName,teacherName,publishedDate,endDate,duration,status,practiceId"+filter+" ORDER BY sortTime DESC,CAST(id AS UNSIGNED) DESC LIMIT ? OFFSET ?",args.toArray());
  attachScores(items);result.put("items",items);
  java.time.LocalDate monday=now.toLocalDate().with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
  List<Object> statsArgs=new ArrayList<>();statsArgs.add(now);statsArgs.add(monday.plusWeeks(1).atStartOfDay());statsArgs.addAll(Arrays.asList(base));
  result.put("stats",db.queryForMap("SELECT COALESCE(SUM(status='AVAILABLE'),0) available,COALESCE(SUM(status='COMPLETED'),0) completed,COALESCE(SUM(status='IN_PROGRESS'),0) inProgress,COALESCE(SUM(status IN ('AVAILABLE','IN_PROGRESS') AND deadline>? AND deadline<=?),0) dueThisWeek FROM ("+source+") x",statsArgs.toArray()));
  result.put("page",page);result.put("size",size);return result;
 }
 public Map<String,Object> results(long student){
  LocalDateTime now=com.simcare.backend.platform.time.BeijingTime.now();
  String joined=ACCESS.replace(" WHERE e.is_delete", " LEFT JOIN exam_attempt a ON a.exam_id=e.id AND a.student_id=? AND a.is_delete=0 WHERE e.is_delete");
  List<Map<String,Object>> rows=db.queryForList("SELECT CAST(e.id AS CHAR) id,e.exam_name name,CAST(e.case_id AS CHAR) caseId,c.case_name caseName,g.teaching_group_name groupName,u.nick_name teacherName,a.practice_id practiceId,DATE_FORMAT(a.update_time,'%Y-%m-%d %H:%i:%s') submittedAt,DATE_FORMAT(e.end_date,'%Y-%m-%d') endDate,e.duration_minutes duration,CASE WHEN a.status='COMPLETED' THEN 'COMPLETED' WHEN (a.id IS NULL AND e.end_date<?) OR a.deadline_at<=? THEN 'EXPIRED' WHEN a.id IS NOT NULL THEN 'IN_PROGRESS' ELSE 'AVAILABLE' END status"+joined+" ORDER BY e.create_time DESC,e.id DESC",now.toLocalDate(),now,student,student);
  attachScores(rows);
  Set<String> eligible=new HashSet<>();for(Map<String,Object> row:rows)if("SUCCEEDED".equals(row.get("aiScoreStatus")))eligible.add(String.valueOf(row.get("id")));
  List<Map<String,Object>> dimensions=new ArrayList<>();
  if(!eligible.isEmpty()){
   List<String> parts=new ArrayList<>();List<Object> args=new ArrayList<>();
   for(String stage:new String[]{"one","two","three","four"}){
    String prefix="practice_stage_"+stage+"_";
    parts.add("SELECT CAST(a.exam_id AS CHAR) examId,COALESCE(NULLIF(r.dimension,''),'其他') dimension,SUM(r.score) score,SUM(r.max_score) maxScore FROM exam_attempt a JOIN "+prefix+"score_job j ON j.practice_id=a.practice_id AND j.is_delete=0 AND j.status='SUCCEEDED' JOIN "+prefix+"score_result r ON r.job_id=j.id AND r.practice_id=j.practice_id AND r.is_delete=0 WHERE a.student_id=? AND a.is_delete=0 AND a.status='COMPLETED' GROUP BY a.exam_id,r.dimension");args.add(student);
   }
   for(Map<String,Object> row:db.queryForList(String.join(" UNION ALL ",parts),args.toArray()))if(eligible.contains(String.valueOf(row.get("examId"))))dimensions.add(row);
  }
  Map<String,Object> result=new LinkedHashMap<>();result.put("exams",rows);result.put("dimensions",dimensions);return result;
 }
 public void attachScores(List<Map<String,Object>> items){
  List<Object> ids=new ArrayList<>();
  for(Map<String,Object> item:items){item.put("aiScoreStatus","NOT_SUBMITTED");item.put("aiScore",null);item.put("aiMaxScore",null);if("COMPLETED".equals(item.get("status"))){item.put("aiScoreStatus","PENDING");if(item.get("practiceId")!=null)ids.add(item.get("practiceId"));}}
  if(!ids.isEmpty()){
   String marks=String.join(",",Collections.nCopies(ids.size(),"?"));List<String> parts=new ArrayList<>();List<Object> args=new ArrayList<>();
   for(String stage:new String[]{"one","two","three","four"}){
    String prefix="practice_stage_"+stage+"_";
    parts.add("SELECT j.practice_id,j.id,j.status,COALESCE(SUM(r.score),0) score,COALESCE(SUM(r.max_score),0) maxScore FROM "+prefix+"score_job j LEFT JOIN "+prefix+"score_result r ON r.job_id=j.id AND r.practice_id=j.practice_id AND r.is_delete=0 WHERE j.is_delete=0 AND j.practice_id IN ("+marks+") GROUP BY j.practice_id,j.id,j.status");args.addAll(ids);
   }
   List<Map<String,Object>> scores=db.queryForList("SELECT x.practice_id,COUNT(*) jobs,SUM(x.status='SUCCEEDED') finished,SUM(x.status='FAILED') failed,SUM(x.score) score,SUM(x.maxScore) maxScore,MAX(p.next_stage) expected FROM ("+String.join(" UNION ALL ",parts)+") x JOIN case_practice p ON p.id=x.practice_id AND p.is_delete=0 GROUP BY x.practice_id",args.toArray());
   for(Map<String,Object> item:items)if("COMPLETED".equals(item.get("status")))for(Map<String,Object> score:scores)if(String.valueOf(item.get("practiceId")).equals(String.valueOf(score.get("practice_id")))){
    boolean done=((Number)score.get("finished")).intValue()==((Number)score.get("expected")).intValue()&&((Number)score.get("jobs")).intValue()==((Number)score.get("expected")).intValue();
    item.put("aiScoreStatus",done?"SUCCEEDED":((Number)score.get("failed")).intValue()>0?"FAILED":"PENDING");if(done){item.put("aiScore",score.get("score"));item.put("aiMaxScore",score.get("maxScore"));}
   }
  }
  for(Map<String,Object> item:items)item.remove("practiceId");
 }
 public Map<String,Object> exam(long student,long id,boolean lock){
  List<Map<String,Object>> rows=db.queryForList("SELECT e.*"+ACCESS+" AND e.id=?"+(lock?" FOR UPDATE":""),student,id);
  if(rows.isEmpty())throw new ApiException(404,"EXAM_NOT_FOUND","考试不存在或您不在该教学组中");return rows.get(0);
 }
 public Map<String,Object> attempt(long student,long exam,boolean lock){
  List<Map<String,Object>> rows=db.queryForList("SELECT a.*,COALESCE(p.next_stage,0) next_stage FROM exam_attempt a LEFT JOIN case_practice p ON p.id=a.practice_id AND p.is_delete=0 WHERE a.student_id=? AND a.exam_id=? AND a.is_delete=0"+(lock?" FOR UPDATE":""),student,exam);
  return rows.isEmpty()?null:rows.get(0);
 }
 public void start(long student,long exam,long caseId,long owner,String snapshot,String key,LocalDateTime now,LocalDateTime deadline){
  db.update("INSERT INTO exam_attempt(exam_id,student_id,case_id,case_owner_id,case_snapshot,attempt_key,started_at,deadline_at,create_user_id,create_time,update_time) VALUES(?,?,?,?,?,?,?,?,?,?,?)",exam,student,caseId,owner,snapshot,key,now,deadline,student,now,now);
 }
 public void submitted(long id,long practice,boolean completed,LocalDateTime now){
  db.update("UPDATE exam_attempt SET practice_id=?,status=?,update_time=? WHERE id=? AND is_delete=0",practice,completed?"COMPLETED":"IN_PROGRESS",now,id);
 }
}
