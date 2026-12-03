package com.simcare.backend.modules.cases.mapper;
import java.util.*;
import java.time.LocalDateTime;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import com.simcare.backend.platform.web.ApiException;
@Repository
public class PracticeRepository {
    private final JdbcTemplate db;
    public PracticeRepository(JdbcTemplate db){this.db=db;}
    public Map<String,Object> lock(long owner,long caseId,String key,int version,int count,LocalDateTime now){
        db.update("INSERT INTO case_practice(create_user_id,case_id,attempt_key,case_version,stage_count,create_time,update_time) VALUES(?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE id=id",owner,caseId,key,version,count,now,now);
        Map<String,Object> row=db.queryForMap("SELECT id,case_id,case_version,next_stage,stage_count FROM case_practice WHERE create_user_id=? AND attempt_key=? AND is_delete=0 FOR UPDATE",owner,key);
        if(((Number)row.get("case_id")).longValue()!=caseId)throw new ApiException(409,"PRACTICE_CONFLICT","练习与案例不匹配");
        return row;
    }
    public String hash(long id,int stage){
        List<String> rows=db.queryForList("SELECT submission_hash FROM "+prefix(stage)+(stage==0?"history":stage==1?"handover":stage==3?"summary":"diagnosis")+" WHERE practice_id=? AND stage_index=? AND is_delete=0",String.class,id,stage);
        return rows.isEmpty()?null:rows.get(0);
    }
    // Table and column identifiers are only supplied by the service's fixed schema mappings.
    public void insert(String module,long id,long process,int index,String name,Map<String,Object> fields,LocalDateTime now){
        if(!Arrays.asList("history","examination","auxiliary","diagnosis","orders","summary","followup","education").contains(module))throw new IllegalArgumentException();
        List<Object> values=new ArrayList<>(Arrays.asList(id,process,index,name));
        StringBuilder columns=new StringBuilder("practice_id,process_id,stage_index,stage_name");
        for(Map.Entry<String,Object> field:fields.entrySet()){columns.append(",`").append(field.getKey()).append("`");values.add(field.getValue());}
        columns.append(",create_time,update_time");values.add(now);values.add(now);
        db.update("INSERT INTO "+prefix(index)+module+"("+columns+") VALUES("+String.join(",",Collections.nCopies(values.size(),"?"))+")",values.toArray());
    }
    public void insertDialogue(long practiceId,long processId,int stageIndex,long userId,int turn,String question,String answer,LocalDateTime now){
        db.update("INSERT INTO "+prefix(stageIndex)+"dialogue(practice_id,process_id,stage_index,create_user_id,turn_number,question,answer,create_time,update_time) VALUES(?,?,?,?,?,?,?,?,?)",practiceId,processId,stageIndex,userId,turn,question,answer,now,now);
    }
    public void enqueueScore(long practiceId,long processId,int stage,long userId,long caseId,int version,String snapshot,LocalDateTime now){
        db.update("INSERT INTO "+prefix(stage)+"score_job(practice_id,process_id,stage_index,user_id,case_id,case_version,snapshot_json,status,next_attempt_at,create_time,update_time) VALUES(?,?,?,?,?,?,?,'PENDING',?,?,?)",practiceId,processId,stage,userId,caseId,version,snapshot,now,now,now);
    }
    public static String prefix(int stage){if(stage==0)return "practice_stage_one_";if(stage==1)return "practice_stage_two_";if(stage==2)return "practice_stage_three_";if(stage==3)return "practice_stage_four_";throw new IllegalArgumentException("Unsupported stage");}
    public void insertHandover(long id,long process,String name,Map<String,String> notes,String reports,String hash,LocalDateTime now){
        db.update("INSERT INTO practice_stage_two_handover(practice_id,process_id,stage_index,stage_name,treatment_summary,risk_communication,postoperative_plan,handover_points,key_results,reports,submission_hash,create_time,update_time) VALUES(?,?,1,?,?,?,?,?,?,?,?,?,?)",id,process,name,notes.getOrDefault("treatmentSummary",""),notes.getOrDefault("riskCommunication",""),notes.getOrDefault("postoperativePlan",""),notes.getOrDefault("handoverPoints",""),notes.getOrDefault("keyResults",""),reports,hash,now,now);
    }
    public void advance(long id,int next,LocalDateTime now){db.update("UPDATE case_practice SET next_stage=?,update_time=? WHERE id=? AND is_delete=0",next,now,id);}
}
