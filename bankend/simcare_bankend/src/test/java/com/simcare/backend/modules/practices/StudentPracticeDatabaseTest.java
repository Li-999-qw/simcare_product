package com.simcare.backend.modules.practices;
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
import com.simcare.backend.modules.practices.application.StudentPracticeService;
import com.simcare.backend.modules.practices.mapper.StudentPracticeRepository;
@EnabledIfEnvironmentVariable(named="SIMCARE_PRACTICE_DB_TEST",matches="true")
class StudentPracticeDatabaseTest {
 @Test void membershipPaginationAttemptOwnershipAndSoftDelete()throws Exception{
  Properties p=new Properties();try(InputStream in=new FileInputStream("application-local.properties")){p.load(in);}
  DriverManagerDataSource ds=new DriverManagerDataSource("jdbc:mysql://172.19.126.82:3306/simcare_database?connectTimeout=5000&socketTimeout=15000",p.getProperty("SIMCARE_DB_USERNAME","root"),p.getProperty("SIMCARE_DB_PASSWORD"));JdbcTemplate db=new JdbcTemplate(ds);
  new TransactionTemplate(new DataSourceTransactionManager(ds)).execute(t->{
   Map<String,Object> fixture=db.queryForMap("SELECT c.id,c.create_user_id FROM case_desing_info c JOIN sys_user u ON u.id=c.create_user_id WHERE c.is_delete=0 AND u.is_delete=0 AND u.permission_id=200 AND EXISTS(SELECT 1 FROM case_desgin_process s WHERE s.case_id=c.id AND s.is_delete=0) LIMIT 1");
   long owner=((Number)fixture.get("create_user_id")).longValue(),caseId=((Number)fixture.get("id")).longValue(),group=-Math.abs(new Random().nextLong()/2),student=db.queryForObject("SELECT id FROM sys_user WHERE permission_id=100 AND is_delete=0 LIMIT 1",Long.class);
   LocalDateTime now=BeijingTime.now();db.update("UPDATE case_desing_info SET is_public=0 WHERE id=?",caseId);assertTrue(new ExamRepository(db).ownedBinding(owner,caseId,false));db.update("INSERT INTO teaching_group(id,teaching_group_name,teaching_group_user_id,create_time,update_time) VALUES(?,?,?,?,?)",group,"考试验证组",owner,now,now);
   db.update("INSERT INTO teaching_group_student(id,teaching_group_id,student_id,create_time,update_time) VALUES(?,?,?,?,?)",group,group,student,now,now);
   StudentPracticeRepository repository=new StudentPracticeRepository(db);
   assertThrows(ApiException.class,()->repository.allowed(student,caseId));
   db.update("UPDATE case_desing_info SET is_public=1 WHERE id=?",caseId);
   assertNotNull(repository.allowed(student,caseId));assertTrue(((Number)repository.list(student,"",1,9).get("total")).longValue()>0);assertEquals(0L,repository.list(-998,"",1,9).get("total"));assertThrows(ApiException.class,()->repository.allowed(-998,caseId));
   ObjectMapper json=new ObjectMapper();CaseRepository cases=new CaseRepository(db,json);CaseDraft draft=cases.detail(owner,caseId);
   PracticeService practice=new PracticeService(new CaseService(cases,null,null),cases,new PracticeRepository(db),json,new PracticeEvaluationService(null,null,null,json,null));
   StudentPracticeService service=new StudentPracticeService(repository,cases,practice,new PracticeFeedbackRepository(db,json),json,null,null,null,null,null);
   User actor=new User();actor.id=student;actor.permissionId=100;
   long sessionId=Long.parseLong(service.start(actor,caseId).get("sessionId").toString());
   assertEquals(String.valueOf(sessionId),service.start(actor,caseId).get("sessionId"));
   assertThrows(ApiException.class,()->repository.session(-998,sessionId,false));
   PracticeSubmission submission=new PracticeSubmission();submission.attemptKey="forged-key";submission.caseVersion=draft.version;submission.sceneId=draft.scenes.get(0).id;submission.notes.put("complaint","考试集成验证");
   Map<String,Object> saved=service.submit(actor,sessionId,caseId,submission);long practiceId=Long.parseLong(saved.get("practiceId").toString());
   assertEquals(practiceId,((Number)repository.session(student,sessionId,false).get("practice_id")).longValue());
   assertEquals(student,db.queryForObject("SELECT create_user_id FROM case_practice WHERE id=?",Long.class,practiceId));
   assertEquals(student,db.queryForObject("SELECT user_id FROM practice_stage_one_score_job WHERE practice_id=?",Long.class,practiceId));
   assertEquals("考试集成验证",db.queryForObject("SELECT complaint FROM practice_stage_one_history WHERE practice_id=?",String.class,practiceId));
   assertEquals(saved.get("practiceId"),service.submit(actor,sessionId,caseId,submission).get("practiceId"));
   assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM practice_stage_one_history WHERE practice_id=?",Integer.class,practiceId));
   db.update("UPDATE case_desing_info SET is_public=0 WHERE id=?",caseId);
   assertThrows(ApiException.class,()->service.detail(actor,sessionId,caseId));
   t.setRollbackOnly();return null;
  });
 }
}


