package com.simcare.backend.modules.cases.application;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.simcare.backend.modules.cases.dto.*;
import com.simcare.backend.modules.cases.mapper.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.util.*;
import java.io.*;
import static org.junit.jupiter.api.Assertions.*;
@EnabledIfEnvironmentVariable(named="SIMCARE_PRACTICE_DB_TEST",matches="true")
class EvaluationReadTest {
 @Test void focusedReadsPreserveAllEvaluationEvidence()throws Exception{
  Properties p=new Properties();try(InputStream in=new FileInputStream("application-local.properties")){p.load(in);}
  JdbcTemplate db=new JdbcTemplate(new DriverManagerDataSource("jdbc:mysql://172.19.126.82:3306/simcare_database?connectTimeout=5000",p.getProperty("SIMCARE_DB_USERNAME","root"),p.getProperty("SIMCARE_DB_PASSWORD")));
  Map<String,Object> row=db.queryForMap("SELECT c.id,c.create_user_id FROM case_desing_info c WHERE c.is_delete=0 AND EXISTS(SELECT 1 FROM case_design_score_item s WHERE s.case_id=c.id AND s.process_stage='1' AND s.is_delete=0) ORDER BY c.id LIMIT 1");
  long id=((Number)row.get("id")).longValue(),owner=((Number)row.get("create_user_id")).longValue();ObjectMapper json=new ObjectMapper();CaseRepository repo=new CaseRepository(db,json);
  long start=System.nanoTime();CaseDraft full=repo.detail(owner,id);long fullMs=(System.nanoTime()-start)/1000000;
  PracticeEvaluationRequest r=new PracticeEvaluationRequest();for(int i=0;i<full.scenes.get(0).reports.size();i++){r.applied.add(i);r.viewedReports.add(i);}
  List<Map<String,Object>> bodies=repo.bodyItems();if(!bodies.isEmpty()){PracticeSubmission.Exam exam=new PracticeSubmission.Exam();exam.performedAt="2026-11-24T01:00:00Z";exam.itemIds.add(String.valueOf(bodies.get(0).get("id")));r.examinations.add(exam);}
  start=System.nanoTime();CaseDraft focused=repo.evaluationDetail(owner,id,0,!r.examinations.isEmpty(),!r.applied.isEmpty(),new HashSet<>(r.viewedReports));long focusedMs=(System.nanoTime()-start)/1000000;
  List<CaseDraft.Score> rules=new ArrayList<>();for(CaseDraft.Score score:full.scores)if(score.stage==1)rules.add(score);
  PracticeEvaluationService service=new PracticeEvaluationService(null,null,null,json,null);
  assertEquals(json.writeValueAsString(service.context(full,r,rules,bodies)),json.writeValueAsString(service.context(focused,r,focused.scores,bodies)));
  System.out.println("Evaluation DB reads (ms): full="+fullMs+", focused="+focusedMs+"; equivalent evidence verified");
 }
}
