package com.simcare.backend.modules.cases.mapper;
import com.fasterxml.jackson.databind.*;
import com.simcare.backend.platform.web.ApiException;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
@Repository
public class FirstStageCommunicationRepository {
 private final JdbcTemplate db;private final ObjectMapper json;
 public FirstStageCommunicationRepository(JdbcTemplate db,ObjectMapper json){this.db=db;this.json=json;}
 public Map<String,Object> loadWard(long user,long caseId,int version,String attempt){
  List<Map<String,Object>> rows=db.queryForList("SELECT d.diagnosis,d.plan,d.ward_summary FROM case_practice p JOIN practice_stage_three_diagnosis d ON d.practice_id=p.id AND d.stage_index=2 AND d.is_delete=0 WHERE p.create_user_id=? AND p.case_id=? AND p.case_version=? AND p.attempt_key=? AND p.next_stage>=3 AND p.is_delete=0",user,caseId,version,attempt);
  if(rows.size()!=1)throw new ApiException(409,"WARD_STAGE_REQUIRED","请先完成本次练习的病房查房阶段");return rows.get(0);
 }
 public Map<String,Object> load(long user,long caseId,int version,String attempt)throws java.io.IOException{
  List<Map<String,Object>> rows=db.queryForList("SELECT d.diagnosis,d.plan,o.orders FROM case_practice p JOIN practice_stage_one_diagnosis d ON d.practice_id=p.id AND d.stage_index=0 AND d.is_delete=0 JOIN practice_stage_one_orders o ON o.practice_id=p.id AND o.stage_index=0 AND o.is_delete=0 WHERE p.create_user_id=? AND p.case_id=? AND p.case_version=? AND p.attempt_key=? AND p.next_stage>=1 AND p.is_delete=0",user,caseId,version,attempt);
  if(rows.size()!=1)throw new ApiException(409,"FIRST_STAGE_REQUIRED","未找到本次练习第一阶段记录，请先完成第一阶段保存");
  Map<String,Object> row=rows.get(0),out=new LinkedHashMap<>();out.put("医生填写的临床诊断",row.get("diagnosis"));out.put("医生填写的诊疗计划",row.get("plan"));
  List<JsonNode> orders=new ArrayList<>();for(JsonNode order:json.readTree(String.valueOf(row.get("orders"))))if(!order.path("isDelete").asBoolean(false))orders.add(order);
  out.put("医生开具的有效处置及药物医嘱",orders);return out;
 }
}
