package com.simcare.backend.modules.cases.application;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.dto.CaseDraft;
import com.simcare.backend.modules.cases.mapper.PracticeScoreRepository;
import com.simcare.backend.platform.web.ApiException;
import java.util.*;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
@Component
@EnableScheduling
@ConditionalOnProperty(name="simcare.practice-scoring.enabled",havingValue="true",matchIfMissing=true)
public class PracticeScoreWorker {
 private static final org.slf4j.Logger log=org.slf4j.LoggerFactory.getLogger(PracticeScoreWorker.class);
 private final PracticeScoreRepository jobs;private final PracticeEvaluationService evaluation;private final ObjectMapper json;
 public PracticeScoreWorker(PracticeScoreRepository jobs,PracticeEvaluationService evaluation,ObjectMapper json){this.jobs=jobs;this.evaluation=evaluation;this.json=json;}
 // Persistent queue, short claim/commit transactions; the AI call never holds a database lock.
 @Scheduled(fixedDelay=2000,initialDelay=5000)
 public void poll(){
  try{Map<String,Object> job=jobs.claim();if(job!=null)process(job);}catch(Exception e){log.warn("Background scoring unavailable: {}",e.getClass().getSimpleName());}
 }
 void process(Map<String,Object> job){
  try{
   JsonNode snapshot=json.readTree(String.valueOf(job.get("snapshot_json")));
   List<CaseDraft.Score> rubric=json.convertValue(snapshot.path("rubric"),new TypeReference<List<CaseDraft.Score>>(){});
   Map<String,Object> context=json.convertValue(snapshot.path("context"),new TypeReference<Map<String,Object>>(){});
   User actor=new User();actor.id=((Number)job.get("user_id")).longValue();
   Map<String,Object> result=evaluation.evaluateSnapshot(actor,((Number)job.get("case_id")).longValue(),((Number)job.get("case_version")).intValue(),((Number)job.get("stage_index")).intValue(),rubric,context);
   jobs.complete(job,result);
  }catch(Exception e){String code=e instanceof ApiException?((ApiException)e).code:"SCORING_ERROR";jobs.fail(job,code);log.warn("Background scoring job {} failed: {}",job.get("id"),code);}
 }
}
