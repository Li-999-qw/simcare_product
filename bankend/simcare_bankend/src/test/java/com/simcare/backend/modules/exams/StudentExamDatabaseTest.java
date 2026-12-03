package com.simcare.backend.modules.exams;
import java.util.*;import java.io.*;import java.time.*;
import org.junit.jupiter.api.Test;import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;import org.springframework.jdbc.datasource.*;import org.springframework.transaction.support.TransactionTemplate;
import com.simcare.backend.modules.exams.mapper.*;import com.simcare.backend.modules.exams.dto.ExamRequest;import com.simcare.backend.platform.time.BeijingTime;import com.simcare.backend.platform.web.ApiException;
import static org.junit.jupiter.api.Assertions.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.simcare.backend.modules.cases.application.*;
import com.simcare.backend.modules.cases.mapper.*;
import com.simcare.backend.modules.cases.dto.*;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.exams.application.StudentExamService;
@EnabledIfEnvironmentVariable(named="SIMCARE_PRACTICE_DB_TEST",matches="true")
class StudentExamDatabaseTest {
 @Test void membershipPaginationAttemptOwnershipAndSoftDelete()throws Exception{
  Properties p=new Properties();try(InputStream in=new FileInputStream("application-local.properties")){p.load(in);}
  DriverManagerDataSource ds=new DriverManagerDataSource("jdbc:mysql://172.19.126.82:3306/simcare_database?connectTimeout=5000&socketTimeout=15000",p.getProperty("SIMCARE_DB_USERNAME","root"),p.getProperty("SIMCARE_DB_PASSWORD"));JdbcTemplate db=new JdbcTemplate(ds);
  new TransactionTemplate(new DataSourceTransactionManager(ds)).execute(t->{
   Map<String,Object> fixture=db.queryForMap("SELECT c.id,c.create_user_id FROM case_desing_info c JOIN sys_user u ON u.id=c.create_user_id WHERE c.is_delete=0 AND u.is_delete=0 AND u.permission_id=200 AND EXISTS(SELECT 1 FROM case_desgin_process s WHERE s.case_id=c.id AND s.is_delete=0) LIMIT 1");
   long owner=((Number)fixture.get("create_user_id")).longValue(),caseId=((Number)fixture.get("id")).longValue(),group=-Math.abs(new Random().nextLong()/2),student=db.queryForObject("SELECT id FROM sys_user WHERE permission_id=100 AND is_delete=0 LIMIT 1",Long.class);
   LocalDateTime now=BeijingTime.now();db.update("UPDATE case_desing_info SET is_public=0 WHERE id=?",caseId);assertTrue(new ExamRepository(db).ownedBinding(owner,caseId,false));db.update("INSERT INTO teaching_group(id,teaching_group_name,teaching_group_user_id,create_time,update_time) VALUES(?,?,?,?,?)",group,"考试验证组",owner,now,now);
   db.update("INSERT INTO teaching_group_student(id,teaching_group_id,student_id,create_time,update_time) VALUES(?,?,?,?,?)",group,group,student,now,now);
   ExamRequest r=new ExamRequest();r.name="student_exam_test_"+UUID.randomUUID();r.groupId=group;r.caseId=caseId;r.endDate=now.toLocalDate().plusDays(1);r.duration=60;
   new ExamRepository(db).insert(owner,r);long exam=db.queryForObject("SELECT id FROM exam_info WHERE exam_name=?",Long.class,r.name);StudentExamRepository repository=new StudentExamRepository(db);
   assertEquals(1L,repository.list(student,r.name,1,10).get("total"));assertEquals(1L,repository.list(student,r.name,1,10,"AVAILABLE").get("total"));assertEquals(0L,repository.list(student,r.name,1,10,"COMPLETED").get("total"));assertNotNull(repository.list(student,r.name,1,10).get("stats"));assertEquals(0L,repository.list(-998,r.name,1,10).get("total"));assertThrows(ApiException.class,()->repository.exam(-998,exam,false));
   assertNotNull(repository.exam(student,exam,true));String key=UUID.randomUUID().toString();ObjectMapper json=new ObjectMapper();CaseRepository cases=new CaseRepository(db,json);CaseDraft draft=cases.detail(owner,caseId);String snapshot;try{snapshot=json.writeValueAsString(draft);}catch(Exception ex){throw new RuntimeException(ex);}repository.start(student,exam,caseId,owner,snapshot,key,now,now.plusHours(1));Map<String,Object>a=repository.attempt(student,exam,true);assertEquals(key,a.get("attempt_key"));assertEquals(student,((Number)a.get("create_user_id")).longValue());assertNull(repository.attempt(-998,exam,false));assertEquals("IN_PROGRESS",((Map<?,?>)((List<?>)repository.list(student,r.name,1,10).get("items")).get(0)).get("status"));
   PracticeService practice=new PracticeService(new CaseService(cases,null,null),cases,new PracticeRepository(db),json,new PracticeEvaluationService(null,null,null,json,null));
   StudentExamService service=new StudentExamService(repository,cases,practice,new PracticeFeedbackRepository(db,json),json,null,null,null,null);
   User actor=new User();actor.id=student;actor.permissionId=100;
   PracticeSubmission submission=new PracticeSubmission();submission.attemptKey="forged-key";submission.caseVersion=draft.version;submission.sceneId=draft.scenes.get(0).id;submission.notes.put("complaint","考试集成验证");
   Map<String,Object> saved=service.submit(actor,exam,caseId,submission);long practiceId=Long.parseLong(saved.get("practiceId").toString());
   assertEquals(practiceId,((Number)repository.attempt(student,exam,false).get("practice_id")).longValue());
   assertEquals(student,db.queryForObject("SELECT create_user_id FROM case_practice WHERE id=?",Long.class,practiceId));
   assertEquals(student,db.queryForObject("SELECT user_id FROM practice_stage_one_score_job WHERE practice_id=?",Long.class,practiceId));
   assertEquals("考试集成验证",db.queryForObject("SELECT complaint FROM practice_stage_one_history WHERE practice_id=?",String.class,practiceId));
   assertEquals(saved.get("practiceId"),service.submit(actor,exam,caseId,submission).get("practiceId"));
   assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM practice_stage_one_history WHERE practice_id=?",Integer.class,practiceId));
   db.update("UPDATE exam_attempt SET status='COMPLETED' WHERE exam_id=? AND student_id=?",exam,student);
   Map<?,?> pending=(Map<?,?>)((List<?>)repository.list(student,r.name,1,10).get("items")).get(0);assertEquals("PENDING",pending.get("aiScoreStatus"));assertNull(pending.get("aiScore"));
   db.update("UPDATE practice_stage_one_score_job SET status='SUCCEEDED' WHERE practice_id=?",practiceId);
   Map<?,?> scored=(Map<?,?>)((List<?>)repository.list(student,r.name,1,10).get("items")).get(0);assertEquals("SUCCEEDED",scored.get("aiScoreStatus"));assertNotNull(scored.get("aiScore"));
   ExamResultsRepository resultRepository=new ExamResultsRepository(db,repository);
   com.simcare.backend.modules.exams.application.ExamResultsService results=new com.simcare.backend.modules.exams.application.ExamResultsService(resultRepository,new PracticeFeedbackRepository(db,json));
   User teacher=new User();teacher.id=owner;teacher.permissionId=200;User other=new User();other.id=-998;other.permissionId=200;
   assertThrows(ApiException.class,()->results.list(actor,exam,"","","name",1,10));
   assertThrows(ApiException.class,()->results.list(other,exam,"","","name",1,10));
   Map<String,Object> overview=results.list(teacher,exam,"","COMPLETED","scoreDesc",1,10);
   assertEquals(1,overview.get("total"));assertEquals(1,((Map<?,?>)overview.get("stats")).get("graded"));
   long attemptId=db.queryForObject("SELECT id FROM exam_attempt WHERE exam_id=? AND student_id=?",Long.class,exam,student);
   assertThrows(ApiException.class,()->results.detail(other,attemptId));
   assertNotNull(results.detail(teacher,attemptId).get("feedback"));
   assertThrows(ApiException.class,()->results.analytics(actor,exam));
   assertThrows(ApiException.class,()->results.analytics(other,exam));
   Map<String,Object> analysis=results.analytics(teacher,exam);
   assertEquals(1,((List<?>)analysis.get("students")).size());
   assertNotNull(analysis.get("items"));

   com.simcare.backend.modules.exams.application.ManualScoreService manual=new com.simcare.backend.modules.exams.application.ManualScoreService(results,db);
   assertThrows(ApiException.class,()->manual.read(other,attemptId));
   assertThrows(ApiException.class,()->manual.read(actor,attemptId));
   db.update("UPDATE practice_stage_one_score_job SET snapshot_json=? WHERE practice_id=?","{\"context\":{\"rubric\":[{\"id\":\"123\",\"name\":\"test\",\"maxScore\":5}],\"evidence\":[]}}",practiceId);
   com.simcare.backend.modules.exams.dto.ManualScoreRequest input=new com.simcare.backend.modules.exams.dto.ManualScoreRequest();input.version=0;input.items=new ArrayList<>();
   com.simcare.backend.modules.exams.dto.ManualScoreRequest.Item entry=new com.simcare.backend.modules.exams.dto.ManualScoreRequest.Item();entry.stage=0;entry.id="123";entry.score=new java.math.BigDecimal("6");input.items.add(entry);
   assertThrows(ApiException.class,()->manual.save(teacher,attemptId,input));
   entry.score=new java.math.BigDecimal("3.50");entry.remark="review";
   assertEquals(1,manual.save(teacher,attemptId,input).get("version"));
   assertThrows(ApiException.class,()->manual.save(teacher,attemptId,input));
   Map<?,?> restored=(Map<?,?>)manual.read(teacher,attemptId).get("manual");
   assertEquals("3.50",((Map<?,?>)((List<?>)restored.get("items")).get(0)).get("score").toString());
   input.version=1;entry.score=java.math.BigDecimal.ZERO;
   assertEquals(2,manual.save(teacher,attemptId,input).get("version"));
   assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM exam_manual_review WHERE attempt_id=?",Integer.class,attemptId));
   assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM exam_manual_score s JOIN exam_manual_review r ON r.id=s.review_id WHERE r.attempt_id=?",Integer.class,attemptId));
   assertEquals(0,java.math.BigDecimal.ZERO.compareTo((java.math.BigDecimal)((Map<?,?>)manual.read(teacher,attemptId).get("manual")).get("total")));
   Map<?,?> exported=(Map<?,?>)results.export(teacher,exam,"","COMPLETED","name");
   assertTrue(exported.get("name").toString().endsWith(".xlsx"));
   try(java.util.zip.ZipInputStream zip=new java.util.zip.ZipInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(exported.get("content").toString())))){int count=0;while(zip.getNextEntry()!=null)count++;assertEquals(5,count);}catch(IOException failure){throw new RuntimeException(failure);}
   db.update("UPDATE teaching_group_student SET is_delete=1,update_time=? WHERE id=?",now,group);assertEquals(0L,repository.list(student,r.name,1,10).get("total"));assertThrows(ApiException.class,()->repository.exam(student,exam,false));
   t.setRollbackOnly();return null;
  });
 }
}


