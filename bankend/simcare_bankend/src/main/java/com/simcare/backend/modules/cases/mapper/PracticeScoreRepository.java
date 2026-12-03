package com.simcare.backend.modules.cases.mapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.simcare.backend.platform.time.BeijingTime;
import java.util.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
@Repository
public class PracticeScoreRepository {
 private final JdbcTemplate db;private final ObjectMapper json;
 public PracticeScoreRepository(JdbcTemplate db,ObjectMapper json){this.db=db;this.json=json;}
 @Transactional
 public Map<String,Object> claim(){for(int stage=0;stage<4;stage++){Map<String,Object> job=claimStage(stage);if(job!=null)return job;}return null;}
 private Map<String,Object> claimStage(int stage){
  String table=PracticeRepository.prefix(stage)+"score_job";
  LocalDateTime now=BeijingTime.now();
  db.update("UPDATE "+table+" SET status='FAILED',error_code='WORKER_INTERRUPTED',lease_token=NULL,lease_until=NULL,update_time=? WHERE is_delete=0 AND status='RUNNING' AND lease_until<? AND attempt_count>=3",now,now);
  List<Map<String,Object>> rows=db.queryForList("SELECT * FROM "+table+" WHERE is_delete=0 AND attempt_count<3 AND ((status='PENDING' AND next_attempt_at<=?) OR (status='RUNNING' AND lease_until<?)) ORDER BY next_attempt_at,id LIMIT 1 FOR UPDATE",now,now);
  if(rows.isEmpty())return null;
  Map<String,Object> job=rows.get(0);String token=UUID.randomUUID().toString();
  db.update("UPDATE "+table+" SET status='RUNNING',attempt_count=attempt_count+1,lease_token=?,lease_until=?,update_time=? WHERE id=?",token,now.plusMinutes(3),now,job.get("id"));
  job.put("lease_token",token);job.put("attempt_count",((Number)job.get("attempt_count")).intValue()+1);return job;
 }
 @Transactional(rollbackFor=Exception.class)
 public void complete(Map<String,Object> job,Map<String,Object> result)throws Exception{
  String prefix=PracticeRepository.prefix(((Number)job.get("stage_index")).intValue()),table=prefix+"score_job";
  List<String> active=db.queryForList("SELECT lease_token FROM "+table+" WHERE id=? AND status='RUNNING' AND is_delete=0 FOR UPDATE",String.class,job.get("id"));
  if(active.isEmpty()||!Objects.equals(active.get(0),job.get("lease_token")))return;
  LocalDateTime now=BeijingTime.now();
  for(Object value:(List<?>)result.get("items")){
   Map<?,?> item=(Map<?,?>)value;List<String> evidence=new ArrayList<>();
   for(Object ref:(List<?>)item.get("evidence"))evidence.add(String.valueOf(((Map<?,?>)ref).get("id")));
   db.update("INSERT INTO "+prefix+"score_result(practice_id,process_id,stage_index,score_item_id,job_id,score_name,dimension,score,max_score,reason,evidence_ids,create_time,update_time) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",job.get("practice_id"),job.get("process_id"),job.get("stage_index"),Long.parseLong(String.valueOf(item.get("id"))),job.get("id"),item.get("name"),item.get("dimension"),new BigDecimal(String.valueOf(item.get("score"))),new BigDecimal(String.valueOf(item.get("maxScore"))),item.get("reason"),json.writeValueAsString(evidence),now,now);
  }
  db.update("UPDATE "+table+" SET status='SUCCEEDED',error_code=NULL,lease_token=NULL,lease_until=NULL,update_time=? WHERE id=?",now,job.get("id"));
 }
 public void fail(Map<String,Object> job,String code){
  String table=PracticeRepository.prefix(((Number)job.get("stage_index")).intValue())+"score_job";
  int attempts=((Number)job.get("attempt_count")).intValue();LocalDateTime now=BeijingTime.now();
  db.update("UPDATE "+table+" SET status=?,error_code=?,lease_token=NULL,lease_until=NULL,next_attempt_at=?,update_time=? WHERE id=? AND status='RUNNING' AND lease_token=? AND is_delete=0",attempts>=3?"FAILED":"PENDING",code,now.plusSeconds(attempts*15L),now,job.get("id"),job.get("lease_token"));
 }
}
