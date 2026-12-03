package com.simcare.backend.modules.cases.application;
import com.fasterxml.jackson.databind.*;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.dto.*;
import com.simcare.backend.modules.cases.mapper.*;
import com.simcare.backend.platform.time.BeijingTime;
import com.simcare.backend.platform.web.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.time.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;

@Service
public class PracticeService {
    private final CaseService cases;
    private final CaseRepository caseRepository;
    private final PracticeRepository repository;
    private final ObjectMapper json;
    private final PracticeEvaluationService evaluation;
    private static final String[] HISTORY={"general","complaint","illnessHistory","pastHistory","allergyHistory","personalHistory","familyHistory","maritalHistory","information"};
    private static final String[] HISTORY_COLUMNS={"general_info","complaint","illness_history","past_history","allergy_history","personal_history","family_history","marital_history","information"};
    private static final String[] ORDER_FIELDS={"id","kind","name","medicineId","dose","unit","frequency","route","duration","total","parameters","orderType","note","isDelete","reconciliation","sourceId"};
    public PracticeService(CaseService cases,CaseRepository caseRepository,PracticeRepository repository,ObjectMapper json,PracticeEvaluationService evaluation){this.evaluation=evaluation;this.cases=cases;this.caseRepository=caseRepository;this.repository=repository;this.json=json.copy().configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS,true);}
    @Transactional(rollbackFor=Exception.class)
    public Map<String,Object> submit(User actor,long caseId,PracticeSubmission request){
        if(request.stageIndex>3)throw new ApiException(409,"STAGE_STORAGE_UNAVAILABLE","后续阶段保存暂未开放；当前内容未提交");
        // Lock the case first: edits cannot alter the stage identities during submission.
        caseRepository.require(actor.id,caseId,true);
        CaseDraft draft=cases.detail(actor,caseId);
        return submitSnapshot(actor,caseId,request,draft);
    }
    @Transactional(rollbackFor=Exception.class)
    public Map<String,Object> submitSnapshot(User actor,long caseId,PracticeSubmission request,CaseDraft draft){
        if(request.stageIndex>3)throw new ApiException(409,"STAGE_STORAGE_UNAVAILABLE","阶段不存在");
        if(request.caseVersion!=draft.version)throw new ApiException(409,"CASE_CHANGED","案例已修改，请重新进入练习；当前内容尚未提交");
        if(request.stageIndex<0||request.stageIndex>=draft.scenes.size())invalid("阶段不存在");
        CaseDraft.Scene scene=draft.scenes.get(request.stageIndex);
        if(!Objects.equals(scene.id,request.sceneId))invalid("阶段与案例不匹配");
        for(String value:request.notes.values())if(value==null||value.length()>10000)invalid("记录内容不能超过10000字");
        LocalDateTime now=BeijingTime.now();
        Map<String,Object> practice=repository.lock(actor.id,caseId,request.attemptKey,request.caseVersion,draft.scenes.size(),now);
        if(((Number)practice.get("case_version")).intValue()!=request.caseVersion)throw new ApiException(409,"CASE_CHANGED","本次练习的案例版本已改变，请重新进入练习");
        long id=((Number)practice.get("id")).longValue();
        int next=((Number)practice.get("next_stage")).intValue();
        String hash=digest(request);
        if(request.stageIndex<next){
            if(!hash.equals(repository.hash(id,request.stageIndex)))throw new ApiException(409,"STAGE_SAVED","此阶段已保存，不能重复修改提交");
            return response(id,request.stageIndex+1,draft.scenes.size());
        }
        if(request.stageIndex!=next)throw new ApiException(409,"STAGE_ORDER","请按顺序完成各阶段");
        if(next==3){
            DischargeRecords.validate(request, true);
            Map<String,Object> summary=fields("condition_text",text(request,"dischargeCondition"));summary.put("submission_hash",hash);
            repository.insert("summary",id,Long.parseLong(scene.id),next,scene.name,summary,now);
            repository.insert("orders",id,Long.parseLong(scene.id),next,scene.name,fields("orders",encode(request.orders)),now);
            repository.insert("followup",id,Long.parseLong(scene.id),next,scene.name,fields("plans",encode(request.discharge.followups)),now);
            Map<String,Object> education=new LinkedHashMap<>();for(String key:DischargeRecords.EDUCATION)education.put(key,text(request,key));education.put("understanding","");
            repository.insert("education",id,Long.parseLong(scene.id),next,scene.name,education,now);
            return finish(actor,caseId,draft,request,id,next,now,Collections.emptyList());
        }
        if(next==1){
            for(String key:Arrays.asList("treatmentSummary","riskCommunication","postoperativePlan","handoverPoints","keyResults"))if(text(request,key).length()>8000)invalid("交接记录每项不能超过8000字");
            if(!request.examinations.isEmpty()||!request.orders.isEmpty())invalid("介入治疗阶段请填写交接与处置记录");
            List<Map<String,Object>> viewed=new ArrayList<>();
            if(!request.applied.containsAll(request.viewedReports))invalid("查看报告必须先申请");
            for(Integer index:new LinkedHashSet<>(request.viewedReports)){if(index<0||index>=scene.reports.size())invalid("报告不属于当前阶段");ReportDraft report=scene.reports.get(index);Map<String,Object> item=fields("id",report.id);item.put("title",report.title);item.put("kind",report.kind);viewed.add(item);}
            repository.insertHandover(id,Long.parseLong(scene.id),scene.name,request.notes,encode(viewed),hash,now);
            return finish(actor,caseId,draft,request,id,next,now,Collections.emptyList());
        }
        Map<String,Object> history=new LinkedHashMap<>();
        for(int i=0;i<HISTORY.length;i++)history.put(HISTORY_COLUMNS[i],text(request,HISTORY[i]));
        history.put("submission_hash",hash);
        List<Map<String,Object>> batches=new ArrayList<>();
        Map<String,Map<String,Object>> bodyItems=new HashMap<>();
        List<Map<String,Object>> bodyDefinitions=caseRepository.bodyItems();
        for(Map<String,Object> item:bodyDefinitions)bodyItems.put(String.valueOf(item.get("id")),item);
        Map<String,String> overrides=new HashMap<>();
        for(CaseDraft.BodyValue value:draft.bodyValues)overrides.put(value.itemId,value.value);
        for(PracticeSubmission.Exam exam:request.examinations){
            LocalDateTime performed;
            try{performed=LocalDateTime.ofInstant(Instant.parse(exam.performedAt),ZoneId.of("Asia/Shanghai"));}catch(Exception e){throw new ApiException(400,"EXAM_TIME","查体时间格式不正确");}
            List<Map<String,Object>> details=new ArrayList<>();
            for(String itemId:new LinkedHashSet<>(exam.itemIds)){
                Map<String,Object> item=bodyItems.get(itemId);
                if(item==null)invalid("查体项目不存在，请重新进入练习");
                Map<String,Object> detail=new LinkedHashMap<>(item);
                detail.remove("defaultValue");
                detail.put("value",overrides.containsKey(itemId)?overrides.get(itemId):Objects.toString(item.get("defaultValue"),"未配置结果"));
                details.add(detail);
            }
            Map<String,Object> batch=new LinkedHashMap<>();batch.put("sequence",batches.size()+1);batch.put("performedAt",performed.toString());batch.put("items",details);batches.add(batch);
        }
        List<Map<String,Object>> reports=new ArrayList<>();
        for(Integer index:new LinkedHashSet<>(request.applied)){
            if(index==null||index<0||index>=scene.reports.size())invalid("报告不属于当前阶段");
            ReportDraft report=scene.reports.get(index);
            Map<String,Object> snapshot=new LinkedHashMap<>();snapshot.put("id",report.id);snapshot.put("kind",report.kind);snapshot.put("title",report.title);snapshot.put("exam",report.exam);reports.add(snapshot);
        }
        List<Map<String,Object>> orders=new ArrayList<>();
        for(Map<String,Object> input:request.orders){
            if(input==null)invalid("医嘱格式不正确");
            Map<String,Object> order=new LinkedHashMap<>();
            for(String field:ORDER_FIELDS){
                Object value=input.get(field);
                if(value==null)continue;
                if("isDelete".equals(field)){if(!(value instanceof Boolean))invalid("医嘱删除状态不正确");}
                else if(!(value instanceof String)||((String)value).length()>2000)invalid("医嘱字段格式不正确或过长");
                order.put(field,value);
            }
            if(!Arrays.asList("药物医嘱","处置医嘱").contains(order.get("kind"))||Objects.toString(order.get("name"),"").trim().isEmpty())invalid("请填写医嘱类型和名称");
            orders.add(order);
        }
        long process=Long.parseLong(scene.id);
        if(next==0)repository.insert("history",id,process,next,scene.name,history,now);
        repository.insert("examination",id,process,next,scene.name,fields("batches",encode(batches)),now);
        Map<String,Object> auxiliary=fields("reports",encode(reports));auxiliary.put("conclusion",text(request,"auxiliary"));
        repository.insert("auxiliary",id,process,next,scene.name,auxiliary,now);
        Map<String,Object> diagnosis=new LinkedHashMap<>();for(String key:Arrays.asList("diagnosis","evidence","differential","plan"))diagnosis.put(key,text(request,key));
        if(next==2){diagnosis.put("ward_summary",text(request,"wardSummary"));diagnosis.put("submission_hash",hash);}
        repository.insert("diagnosis",id,process,next,scene.name,diagnosis,now);
        repository.insert("orders",id,process,next,scene.name,fields("orders",encode(orders)),now);
        return finish(actor,caseId,draft,request,id,next,now,bodyDefinitions);
    }
    private Map<String,Object> finish(User actor,long caseId,CaseDraft draft,PracticeSubmission request,long id,int next,LocalDateTime now,List<Map<String,Object>> bodyDefinitions){
        long process=Long.parseLong(draft.scenes.get(next).id);int turn=0;
        for(PracticeSubmission.Dialogue dialogue:request.dialogues){
            repository.insertDialogue(id,process,next,actor.id,++turn,dialogue.question,dialogue.answer,now);
        }
        List<CaseDraft.Score> rubric=new ArrayList<>();for(CaseDraft.Score score:draft.scores)if(score.stage==next+1)rubric.add(score);
        Map<String,Object> snapshot=new LinkedHashMap<>();snapshot.put("rubric",rubric);snapshot.put("context",evaluation.context(draft,request,rubric,bodyDefinitions));
        repository.enqueueScore(id,process,next,actor.id,caseId,draft.version,encode(snapshot),now);
        repository.advance(id,next+1,now);
        return response(id,next+1,draft.scenes.size());
    }
    private String text(PracticeSubmission r,String key){return r.notes.getOrDefault(key,"");}
    private Map<String,Object> fields(String key,Object value){Map<String,Object> result=new LinkedHashMap<>();result.put(key,value);return result;}
    private Map<String,Object> response(long id,int next,int count){Map<String,Object> result=fields("practiceId",String.valueOf(id));result.put("nextStage",next);result.put("completed",next>=count);return result;}
    private String encode(Object value){try{return json.writeValueAsString(value);}catch(Exception e){throw new ApiException(400,"PRACTICE_FORMAT","练习记录格式不正确");}}
    private String digest(Object value){try{byte[] hash=MessageDigest.getInstance("SHA-256").digest(encode(value).getBytes(StandardCharsets.UTF_8));StringBuilder result=new StringBuilder();for(byte b:hash)result.append(String.format("%02x",b));return result.toString();}catch(Exception e){throw new IllegalStateException(e);}}
    private void invalid(String message){throw new ApiException(400,"PRACTICE_INVALID",message);}
}
