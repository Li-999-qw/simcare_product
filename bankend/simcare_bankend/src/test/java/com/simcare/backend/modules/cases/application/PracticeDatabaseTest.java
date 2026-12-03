package com.simcare.backend.modules.cases.application;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.dto.*;
import com.simcare.backend.modules.cases.mapper.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.*;
import java.io.*;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="SIMCARE_PRACTICE_DB_TEST",matches="true")
class PracticeDatabaseTest {
 @Test void persistsFiveModulesWithSharedIdAndIdempotencyAndRollsBack() throws Exception {
  Properties config=new Properties();try(InputStream in=new FileInputStream("application-local.properties")){config.load(in);}
  DriverManagerDataSource source=new DriverManagerDataSource("jdbc:mysql://172.19.126.82:3306/simcare_database?connectTimeout=5000",config.getProperty("SIMCARE_DB_USERNAME","root"),config.getProperty("SIMCARE_DB_PASSWORD"));
  JdbcTemplate db=new JdbcTemplate(source);ObjectMapper json=new ObjectMapper();
  CaseRepository cases=new CaseRepository(db,json);PracticeRepository repository=new PracticeRepository(db);
  PracticeService service=new PracticeService(new CaseService(cases,null,null),cases,repository,json,new PracticeEvaluationService(null,null,null,json,null));
  Map<String,Object> row=db.queryForMap("SELECT c.id,c.create_user_id FROM case_desing_info c WHERE c.is_delete=0 AND EXISTS(SELECT 1 FROM case_desgin_process p WHERE p.case_id=c.id AND p.is_delete=0) ORDER BY c.id LIMIT 1");
  long caseId=((Number)row.get("id")).longValue();User actor=new User();actor.id=((Number)row.get("create_user_id")).longValue();actor.permissionId=200;
  CaseDraft draft=cases.detail(actor.id,caseId);
  PracticeSubmission request=new PracticeSubmission();request.attemptKey=UUID.randomUUID().toString();request.caseVersion=draft.version;request.sceneId=draft.scenes.get(0).id;
  for(String key:Arrays.asList("general","complaint","illnessHistory","pastHistory","allergyHistory","personalHistory","familyHistory","maritalHistory","information","auxiliary","diagnosis","evidence","differential","plan"))request.notes.put(key,"集成测试记录");
  PracticeSubmission.Dialogue dialogue=new PracticeSubmission.Dialogue();dialogue.question="哪里不舒服？";dialogue.answer="胸口不舒服。";request.dialogues.add(dialogue);request.dialogues.add(dialogue);
  Map<String,Object> item=cases.bodyItems().get(0);PracticeSubmission.Exam exam=new PracticeSubmission.Exam();exam.performedAt="2026-11-24T01:02:03Z";exam.itemIds.add(String.valueOf(item.get("id")));request.examinations.add(exam);request.examinations.add(exam);
  Map<String,Object> order=new LinkedHashMap<>();order.put("name","教学测试医嘱");order.put("kind","处置医嘱");order.put("frequency","一次");request.orders.add(order);
  new TransactionTemplate(new DataSourceTransactionManager(source)).execute(status->{
   Map<String,Object> saved=service.submit(actor,caseId,request);String id=(String)saved.get("practiceId");
   PracticeFeedbackRepository feedback=new PracticeFeedbackRepository(db,json);
   Map<String,Object> pendingFeedback=feedback.read(actor.id,caseId,Long.parseLong(id));
   assertTrue(pendingFeedback.toString().contains("PENDING"));
   assertTrue(pendingFeedback.toString().contains("胸口不舒服"));
   assertThrows(RuntimeException.class,()->feedback.read(-1,caseId,Long.parseLong(id)));
   assertThrows(RuntimeException.class,()->feedback.read(actor.id,-1,Long.parseLong(id)));
   FirstStageCommunicationRepository communication=new FirstStageCommunicationRepository(db,json);
   try{Map<String,Object> context=communication.load(actor.id,caseId,draft.version,request.attemptKey);assertEquals("集成测试记录",context.get("医生填写的临床诊断"));assertEquals("集成测试记录",context.get("医生填写的诊疗计划"));assertTrue(context.get("医生开具的有效处置及药物医嘱").toString().contains("教学测试医嘱"));}catch(Exception e){throw new RuntimeException(e);}
   assertThrows(RuntimeException.class,()->communication.load(-1,caseId,draft.version,request.attemptKey));
   for(String module:Arrays.asList("history","examination","auxiliary","diagnosis","orders"))assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM practice_stage_one_"+module+" WHERE practice_id=?",Integer.class,id));
   assertEquals("集成测试记录",db.queryForObject("SELECT complaint FROM practice_stage_one_history WHERE practice_id=?",String.class,id));
   assertEquals(2,db.queryForObject("SELECT JSON_LENGTH(batches) FROM practice_stage_one_examination WHERE practice_id=?",Integer.class,id));
   assertEquals(saved,service.submit(actor,caseId,request));
   assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM practice_stage_one_score_job WHERE practice_id=?",Integer.class,id));
   Map<String,Object> job=db.queryForMap("SELECT * FROM practice_stage_one_score_job WHERE practice_id=?",id);
   assertTrue(String.valueOf(job.get("snapshot_json")).contains("集成测试记录"));
   db.update("UPDATE practice_stage_one_score_job SET status='RUNNING',lease_token='test' WHERE id=?",job.get("id"));job.put("lease_token","test");
   List<Map<String,Object>> results=new ArrayList<>();
   for(CaseDraft.Score score:draft.scores){if(score.stage!=1)continue;Map<String,Object> result=new LinkedHashMap<>();result.put("id",score.id);result.put("name",score.name);result.put("dimension",score.dimension);result.put("score",0);result.put("maxScore",score.value);result.put("reason","测试评分");result.put("evidence",Collections.emptyList());results.add(result);}
   PracticeScoreRepository scores=new PracticeScoreRepository(db,json);
   try{scores.complete(job,Collections.singletonMap("items",results));scores.complete(job,Collections.singletonMap("items",results));}catch(Exception e){throw new RuntimeException(e);}
   assertEquals(results.size(),db.queryForObject("SELECT COUNT(*) FROM practice_stage_one_score_result WHERE practice_id=? AND process_id=? AND stage_index=0",Integer.class,id,request.sceneId));
   assertEquals("SUCCEEDED",db.queryForObject("SELECT status FROM practice_stage_one_score_job WHERE id=?",String.class,job.get("id")));
   Map<String,Object> feedbackStage=(Map<String,Object>)((List<?>)feedback.read(actor.id,caseId,Long.parseLong(id)).get("stages")).get(0);
   assertEquals("SUCCEEDED",feedbackStage.get("status"));
   assertEquals(results.size(),((List<?>)feedbackStage.get("items")).size());
   assertEquals(2,db.queryForObject("SELECT COUNT(*) FROM practice_stage_one_dialogue WHERE practice_id=?",Integer.class,id));
   assertEquals("胸口不舒服。",db.queryForObject("SELECT answer FROM practice_stage_one_dialogue WHERE practice_id=? AND turn_number=2",String.class,id));
   request.notes.put("complaint","不同内容");assertThrows(RuntimeException.class,()->service.submit(actor,caseId,request));
   User other=new User();other.id=-1;other.permissionId=200;assertThrows(RuntimeException.class,()->service.submit(other,caseId,request));
   if(draft.scenes.size()>1){
    PracticeSubmission second=new PracticeSubmission();second.attemptKey=request.attemptKey;second.caseVersion=draft.version;second.stageIndex=1;second.sceneId=draft.scenes.get(1).id;second.notes.put("riskCommunication","已解释治疗风险");
    PracticeSubmission.Dialogue pair=new PracticeSubmission.Dialogue();pair.question="医生，有什么风险？";pair.answer="我来向您解释本次治疗的风险。";second.dialogues.add(pair);
    Map<String,Object> next=service.submit(actor,caseId,second);assertEquals(2,next.get("nextStage"));assertEquals(next,service.submit(actor,caseId,second));
    assertEquals("已解释治疗风险",db.queryForObject("SELECT risk_communication FROM practice_stage_two_handover WHERE practice_id=?",String.class,id));
    assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM practice_stage_two_dialogue WHERE practice_id=?",Integer.class,id));
    assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM practice_stage_two_score_job WHERE practice_id=?",Integer.class,id));
    Map<String,Object> secondJob=db.queryForMap("SELECT * FROM practice_stage_two_score_job WHERE practice_id=?",id);secondJob.put("lease_token","test-two");db.update("UPDATE practice_stage_two_score_job SET status='RUNNING',lease_token='test-two' WHERE id=?",secondJob.get("id"));
    List<Map<String,Object>> secondResults=new ArrayList<>();for(CaseDraft.Score rule:draft.scores){if(rule.stage!=2)continue;Map<String,Object> result=new LinkedHashMap<>();result.put("id",rule.id);result.put("name",rule.name);result.put("dimension",rule.dimension);result.put("score",0);result.put("maxScore",rule.value);result.put("reason","第二阶段测试评分");result.put("evidence",Collections.emptyList());secondResults.add(result);}
    try{scores.complete(secondJob,Collections.singletonMap("items",secondResults));scores.complete(secondJob,Collections.singletonMap("items",secondResults));}catch(Exception e){throw new RuntimeException(e);}
    assertEquals(secondResults.size(),db.queryForObject("SELECT COUNT(*) FROM practice_stage_two_score_result WHERE practice_id=?",Integer.class,id));
    assertEquals("SUCCEEDED",db.queryForObject("SELECT status FROM practice_stage_two_score_job WHERE id=?",String.class,secondJob.get("id")));
    if(draft.scenes.size()>2){
     PracticeSubmission third=new PracticeSubmission();third.attemptKey=request.attemptKey;third.caseVersion=draft.version;third.stageIndex=2;third.sceneId=draft.scenes.get(2).id;third.notes.put("diagnosis","病情稳定");third.notes.put("differential","继续观察");third.notes.put("wardSummary","第三阶段查房总结");third.dialogues.add(pair);third.examinations.add(exam);third.orders.add(order);
     Map<String,Object> thirdSaved=service.submit(actor,caseId,third);assertEquals(3,thirdSaved.get("nextStage"));assertEquals(thirdSaved,service.submit(actor,caseId,third));
     for(String module:Arrays.asList("diagnosis","examination","auxiliary","orders","dialogue","score_job"))assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM practice_stage_three_"+module+" WHERE practice_id=?",Integer.class,id));
     assertEquals("第三阶段查房总结",db.queryForObject("SELECT ward_summary FROM practice_stage_three_diagnosis WHERE practice_id=?",String.class,id));
     Map<String,Object> thirdJob=db.queryForMap("SELECT * FROM practice_stage_three_score_job WHERE practice_id=?",id);thirdJob.put("lease_token","test-three");db.update("UPDATE practice_stage_three_score_job SET status='RUNNING',lease_token='test-three' WHERE id=?",thirdJob.get("id"));
     List<Map<String,Object>> thirdResults=new ArrayList<>();for(CaseDraft.Score rule:draft.scores){if(rule.stage!=3)continue;Map<String,Object> result=new LinkedHashMap<>();result.put("id",rule.id);result.put("name",rule.name);result.put("dimension",rule.dimension);result.put("score",0);result.put("maxScore",rule.value);result.put("reason","测试评分");result.put("evidence",Collections.emptyList());thirdResults.add(result);}
     try{scores.complete(thirdJob,Collections.singletonMap("items",thirdResults));scores.complete(thirdJob,Collections.singletonMap("items",thirdResults));}catch(Exception e){throw new RuntimeException(e);}
     assertEquals(thirdResults.size(),db.queryForObject("SELECT COUNT(*) FROM practice_stage_three_score_result WHERE practice_id=?",Integer.class,id));
     if(draft.scenes.size()>3){
      PracticeSubmission fourth=new PracticeSubmission();fourth.attemptKey=request.attemptKey;fourth.caseVersion=draft.version;fourth.stageIndex=3;fourth.sceneId=draft.scenes.get(3).id;fourth.discharge=new PracticeSubmission.Discharge();fourth.discharge.confirmed=true;
      PracticeSubmission.Diagnosis diagnosis=new PracticeSubmission.Diagnosis();diagnosis.id="d1";diagnosis.name="临床诊断待排";diagnosis.primary=true;fourth.discharge.diagnoses.add(diagnosis);
      fourth.notes.put("dischargeCondition","症状改善，仍需复查");fourth.notes.put("warning","已说明就医指引");fourth.dialogues.add(pair);
      Map<String,Object> fourthSaved=service.submit(actor,caseId,fourth);assertEquals(4,fourthSaved.get("nextStage"));assertEquals(fourthSaved,service.submit(actor,caseId,fourth));
      for(String module:Arrays.asList("summary","orders","followup","education","dialogue","score_job"))assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM practice_stage_four_"+module+" WHERE practice_id=? AND stage_index=3",Integer.class,id));
      assertEquals("症状改善，仍需复查",db.queryForObject("SELECT condition_text FROM practice_stage_four_summary WHERE practice_id=?",String.class,id));
      Map<String,Object> fourthJob=db.queryForMap("SELECT * FROM practice_stage_four_score_job WHERE practice_id=?",id);assertTrue(fourthJob.get("snapshot_json").toString().contains("已说明就医指引"));
      fourthJob.put("lease_token","test-four");db.update("UPDATE practice_stage_four_score_job SET status='RUNNING',lease_token='test-four' WHERE id=?",fourthJob.get("id"));
      List<Map<String,Object>> fourthResults=new ArrayList<>();for(CaseDraft.Score rule:draft.scores){if(rule.stage!=4)continue;Map<String,Object> result=new LinkedHashMap<>();result.put("id",rule.id);result.put("name",rule.name);result.put("dimension",rule.dimension);result.put("score",0);result.put("maxScore",rule.value);result.put("reason","第四阶段测试评分");result.put("evidence",Collections.emptyList());fourthResults.add(result);}
      try{scores.complete(fourthJob,Collections.singletonMap("items",fourthResults));scores.complete(fourthJob,Collections.singletonMap("items",fourthResults));}catch(Exception e){throw new RuntimeException(e);}
      assertEquals(fourthResults.size(),db.queryForObject("SELECT COUNT(*) FROM practice_stage_four_score_result WHERE practice_id=?",Integer.class,id));
     }
     assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM practice_stage_one_diagnosis WHERE practice_id=? AND stage_index=2",Integer.class,id));
    }
    assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM practice_stage_one_history WHERE practice_id=? AND stage_index=1",Integer.class,id));
   }
   status.setRollbackOnly();return null;
  });
  assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM case_practice WHERE attempt_key=?",Integer.class,request.attemptKey));
 }
}
