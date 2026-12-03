package com.simcare.backend.modules.cases.mapper;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.simcare.backend.platform.web.ApiException;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class PracticeFeedbackRepository {
    private final JdbcTemplate db;
    private final ObjectMapper json;
    public PracticeFeedbackRepository(JdbcTemplate db, ObjectMapper json) { this.db=db; this.json=json; }

    @Transactional(readOnly=true)
    public Map<String,Object> read(long userId, long caseId, long practiceId) {
        List<Map<String,Object>> practices=db.queryForList("SELECT next_stage FROM case_practice WHERE id=? AND case_id=? AND create_user_id=? AND is_delete=0",practiceId,caseId,userId);
        if(practices.isEmpty()) throw new ApiException(404,"PRACTICE_NOT_FOUND","练习记录不存在");
        List<Map<String,Object>> stages=new ArrayList<>();
        int submitted=Math.min(4,((Number)practices.get(0).get("next_stage")).intValue());
        for(int index=0;index<submitted;index++) {
            String prefix=PracticeRepository.prefix(index);
            List<Map<String,Object>> jobs=db.queryForList("SELECT id,status,snapshot_json FROM "+prefix+"score_job WHERE practice_id=? AND stage_index=? AND is_delete=0",practiceId,index);
            Map<String,Object> stage=new LinkedHashMap<>();
            stage.put("index",index);
            stage.put("name",new String[]{"接诊","介入治疗","病房查房","出院日"}[index]);
            stage.put("status","UNAVAILABLE"); stage.put("answers",Collections.emptyList()); stage.put("items",Collections.emptyList());
            if(!jobs.isEmpty()) {
                Map<String,Object> job=jobs.get(0);
                try {
                    JsonNode context=json.readTree(String.valueOf(job.get("snapshot_json"))).path("context");
                    stage.put("name",context.path("stage").asText((String)stage.get("name")));
                    stage.put("status",job.get("status")); stage.put("answers",context.path("evidence"));
                    List<Map<String,Object>> scores=db.queryForList("SELECT score_item_id,score,max_score,reason,evidence_ids FROM "+prefix+"score_result WHERE practice_id=? AND job_id=? AND is_delete=0",practiceId,job.get("id"));
                    Map<String,Map<String,Object>> byId=new HashMap<>();
                    for(Map<String,Object> score:scores) byId.put(String.valueOf(score.get("score_item_id")),score);
                    List<Map<String,Object>> items=new ArrayList<>();
                    for(JsonNode rule:context.path("rubric")) {
                        Map<String,Object> item=json.convertValue(rule,Map.class);
                        item.put("id",rule.path("id").asText());
                        Map<String,Object> score=byId.get(rule.path("id").asText());
                        item.put("score",score==null?null:score.get("score"));
                        item.put("reason",score==null?"":score.get("reason")); item.put("evidenceIds",score==null?Collections.emptyList():json.readTree(String.valueOf(score.get("evidence_ids")))); items.add(item);
                    }
                    stage.put("items",items);
                } catch(java.io.IOException e) { throw new ApiException(500,"FEEDBACK_INVALID","练习记录读取失败，请重试"); }
            }
            stages.add(stage);
        }
        Map<String,Object> result=new LinkedHashMap<>(); result.put("practiceId",String.valueOf(practiceId));result.put("stages",stages);return result;
    }
}
