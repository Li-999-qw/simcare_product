package com.simcare.backend.modules.exams.mapper;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import com.simcare.backend.platform.web.ApiException;
import com.simcare.backend.platform.time.BeijingTime;
@Repository
public class ExamResultsRepository {
 private final JdbcTemplate db; private final StudentExamRepository scores;
 public ExamResultsRepository(JdbcTemplate db,StudentExamRepository scores){this.db=db;this.scores=scores;}
 public List<Map<String,Object>> exams(long teacher){return db.queryForList("SELECT CAST(e.id AS CHAR) id,e.exam_name name,CAST(g.id AS CHAR) groupId,g.teaching_group_name groupName,CAST(c.id AS CHAR) caseId,c.case_name caseName,DATE_FORMAT(e.end_date,'%Y-%m-%d') endDate FROM exam_info e JOIN teaching_group g ON g.id=e.teaching_group_id AND g.is_delete=0 JOIN case_desing_info c ON c.id=e.case_id AND c.is_delete=0 WHERE e.create_user_id=? AND e.is_delete=0 ORDER BY e.create_time DESC,e.id DESC",teacher);}
 public Map<String,Object> exam(long teacher,long exam){List<Map<String,Object>> list=db.queryForList("SELECT e.id,e.exam_name name,e.teaching_group_id groupId,e.case_id caseId,c.case_name caseName,g.teaching_group_name groupName FROM exam_info e JOIN teaching_group g ON g.id=e.teaching_group_id AND g.is_delete=0 JOIN case_desing_info c ON c.id=e.case_id AND c.is_delete=0 WHERE e.id=? AND e.create_user_id=? AND e.is_delete=0",exam,teacher);if(list.isEmpty())throw new ApiException(404,"EXAM_NOT_FOUND","考试不存在或无权查看");return list.get(0);}
 public List<Map<String,Object>> rows(long teacher,long exam){
  Map<String,Object> e=exam(teacher,exam);
  List<Map<String,Object>> rows=db.queryForList("SELECT CAST(u.id AS CHAR) studentId,u.nick_name studentName,u.study_id studyId,CAST(a.id AS CHAR) attemptId,a.practice_id practiceId,CASE WHEN a.status='COMPLETED' THEN 'COMPLETED' WHEN a.id IS NULL THEN 'NOT_STARTED' WHEN a.deadline_at<=? THEN 'EXPIRED' ELSE 'IN_PROGRESS' END status,CASE WHEN a.status='COMPLETED' THEN DATE_FORMAT(a.update_time,'%Y-%m-%d %H:%i:%s') ELSE NULL END submittedAt,CASE WHEN a.status='COMPLETED' THEN GREATEST(0,TIMESTAMPDIFF(SECOND,a.started_at,a.update_time)) ELSE NULL END usedSeconds FROM sys_user u LEFT JOIN exam_attempt a ON a.student_id=u.id AND a.exam_id=? AND a.is_delete=0 WHERE u.is_delete=0 AND u.permission_id=100 AND (a.id IS NOT NULL OR EXISTS(SELECT 1 FROM teaching_group_student s WHERE s.student_id=u.id AND s.teaching_group_id=? AND s.is_delete=0)) ORDER BY u.id",BeijingTime.now(),exam,e.get("groupId"));
  scores.attachScores(rows);return rows;
 }
 public Map<String,Object> attempt(long teacher,long id){List<Map<String,Object>> list=db.queryForList("SELECT a.student_id,a.case_id,a.practice_id,a.status,e.exam_name name,u.nick_name studentName,u.study_id studyId,c.case_name caseName,g.teaching_group_name groupName,DATE_FORMAT(a.update_time,'%Y-%m-%d %H:%i:%s') submittedAt,GREATEST(0,TIMESTAMPDIFF(SECOND,a.started_at,a.update_time)) usedSeconds FROM exam_attempt a JOIN exam_info e ON e.id=a.exam_id AND e.is_delete=0 JOIN sys_user u ON u.id=a.student_id AND u.is_delete=0 JOIN case_desing_info c ON c.id=a.case_id AND c.is_delete=0 JOIN teaching_group g ON g.id=e.teaching_group_id AND g.is_delete=0 WHERE a.id=? AND a.is_delete=0 AND e.create_user_id=?",id,teacher);if(list.isEmpty())throw new ApiException(404,"RESULT_NOT_FOUND","答卷不存在或无权查看");return list.get(0);}

 public List<Map<String,Object>> analytics(long teacher,long exam,Set<String> eligible){
  exam(teacher,exam);
  List<Map<String,Object>> items=new ArrayList<>();
  if(eligible.isEmpty())return items;
  String[] prefixes={"practice_stage_one_","practice_stage_two_","practice_stage_three_","practice_stage_four_"};
  List<String> queries=new ArrayList<>();List<Object> args=new ArrayList<>();
  for(int stage=0;stage<4;stage++){
   String prefix=prefixes[stage];
   queries.add("SELECT "+stage+" stage,CAST(a.id AS CHAR) attemptId,j.id jobId,r.score_name,r.dimension,r.score_item_id,r.score,r.max_score FROM exam_attempt a JOIN "+prefix+"score_job j ON j.practice_id=a.practice_id AND j.is_delete=0 AND j.status='SUCCEEDED' JOIN "+prefix+"score_result r ON r.job_id=j.id AND r.practice_id=j.practice_id AND r.is_delete=0 WHERE a.exam_id=? AND a.is_delete=0 AND a.status='COMPLETED'");args.add(exam);
  }
  List<Map<String,Object>> rows=db.queryForList(String.join(" UNION ALL ",queries),args.toArray());
   for(Map<String,Object> row:rows){
    if(!eligible.contains(String.valueOf(row.get("attemptId")))||row.get("score")==null)continue;
    Map<String,Object> item=new LinkedHashMap<>();item.put("attemptId",row.get("attemptId"));item.put("stage",row.get("stage"));item.put("id",String.valueOf(row.get("score_item_id")));item.put("name",row.get("score_name"));item.put("dimension",Objects.toString(row.get("dimension"),"其他"));item.put("score",row.get("score"));item.put("maxScore",row.get("max_score"));items.add(item);
   }
  return items;
 }
}
