package com.simcare.backend.modules.cases.mapper;
import com.simcare.backend.platform.time.BeijingTime;
import com.simcare.backend.modules.cases.dto.CaseDraft;
import com.simcare.backend.platform.web.ApiException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.*;
import org.springframework.stereotype.Repository;
@Repository public class CaseRepository  {
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final ReportRepository reports;
    public CaseRepository(JdbcTemplate db,ObjectMapper json) {
        this.db=db;
        this.json=json;
        this.reports=new ReportRepository(db,json);
    }
    public Map<String,Object> list(long owner,String keyword,int page,int size) {
        String where=" FROM case_desing_info WHERE create_user_id=? AND is_delete=0 AND case_name LIKE ? ESCAPE '!'";
        String term="%"+keyword.replace("!","!!").replace("%","!%").replace("_","!_")+"%";
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("items",db.queryForList("SELECT CAST(id AS CHAR) id,case_name name,case_overview overview,over_image_url cover,is_public published,version,DATE_FORMAT(CONVERT_TZ(create_time,'+08:00','+00:00'),'%Y-%m-%dT%H:%i:%sZ') createdAt,DATE_FORMAT(CONVERT_TZ(update_time,'+08:00','+00:00'),'%Y-%m-%dT%H:%i:%sZ') updatedAt"+where+" ORDER BY create_time DESC,id DESC LIMIT ? OFFSET ?",owner,term,size,(page-1L)*size));
        result.put("total",db.queryForObject("SELECT COUNT(*)"+where,Long.class,owner,term));
        result.put("page",page);
        result.put("size",size);
        result.put("stats",db.queryForMap("SELECT COUNT(*) total,COALESCE(SUM(is_public=1),0) published,COALESCE(SUM(is_public=0),0) unpublished FROM case_desing_info WHERE create_user_id=? AND is_delete=0",owner));
        return result;
    }
    public Map<String,Object> require(long owner,long id,boolean lock) {
        List<Map<String,Object>> rows=db.queryForList("SELECT patient_info_id patientId,version,is_public published FROM case_desing_info WHERE id=? AND create_user_id=? AND is_delete=0"+(lock?" FOR UPDATE":""),id,owner);
        if(rows.isEmpty())throw new ApiException(404,"CASE_NOT_FOUND","案例不存在或无权访问");
        return rows.get(0);
    }
    public List<Map<String,Object>> dimensions() {
        return db.queryForList("SELECT CAST(id AS CHAR) id,score_type name,png_url pngUrl FROM sys_score WHERE is_delete=0 ORDER BY id LIMIT 100");
    }
    public List<Map<String,Object>> bodyItems() {
        return db.queryForList("SELECT CAST(s.id AS CHAR) id,CAST(b.id AS CHAR) categoryId,b.body_item_name category,s.body_second_item_name section,s.body_third_item_name name,s.default_value defaultValue FROM body_item_second s JOIN body_item b ON b.id=s.body_item_id AND b.is_delete=0 WHERE s.is_delete=0 ORDER BY b.id,s.id LIMIT 2000");
    }
    public CaseDraft detail(long owner,long id) {
        Map<String,Object> state=require(owner,id,false);
        CaseDraft d=new CaseDraft();
        d.identityVersion=1;
        d.version=((Number)state.get("version")).intValue();
        d.info=json.convertValue(db.queryForMap("SELECT case_name name,associate_project subject,case_type type,illness_name diagnosis,case_keyword keywords,teaching_objectives objectives,case_overview overview,estimated_duration duration,over_image_url cover FROM case_desing_info WHERE id=?",id),CaseDraft.Info.class);
        Object patientId=state.get("patientId");
        if(patientId!=null) d.patient=json.convertValue(db.queryForMap("SELECT patient_name name,patient_age age,patient_gender gender,CAST(patient_height AS CHAR) height,CAST(patient_weight AS CHAR) weight,patient_nationality nationality,patient_profession profession,patient_marita_status maritalStatus,patient_current_residence residence,patient_photo photo,patient_chief_complaint complaint,patient_background background,patient_information information,patient_history_illness illnessHistory,patient_history_past pastHistory,patient_person_history personalHistory,patient_history_family familyHistory,patient_history_allergies allergyHistory FROM case_design_patient_info WHERE id=? AND is_delete=0",patientId),CaseDraft.Patient.class);
        for(Map<String,Object> row:db.queryForList("SELECT CAST(id AS CHAR) id,process_name name,scene_image_url image,patient_status status,patient_opening_remarks opening,teaching_aim teaching FROM case_desgin_process WHERE case_id=? AND is_delete=0 ORDER BY process_number,id",id)) {
            Object sceneId=row.get("id");
            CaseDraft.Scene scene=json.convertValue(row,CaseDraft.Scene.class);
            scene.reports=reports.load(sceneId);d.scenes.add(scene);
        }
        for(Map<String,Object> row:db.queryForList("SELECT CAST(id AS CHAR) id,score_type dimension,score_item_name name,CAST(score_value AS CHAR) value,process_stage stage,score_detail detail,full_score_condition full,some_score_condition partial,zero_score_condition zero,safety_critical safetyCritical FROM case_design_score_item WHERE case_id=? AND is_delete=0 ORDER BY id",id))d.scores.add(json.convertValue(row,CaseDraft.Score.class));
        for(Map<String,Object> row:db.queryForList("SELECT CAST(body_second_item_id AS CHAR) itemId,body_value value FROM body_item_value WHERE case_id=? AND is_delete=0 ORDER BY id",id))d.bodyValues.add(json.convertValue(row,CaseDraft.BodyValue.class));
        return d;
    }
    public CaseDraft evaluationDetail(long owner,long id,int stage,boolean hasExams,boolean hasReports,Set<Integer> viewed) {
        Map<String,Object> state=require(owner,id,false);
        CaseDraft d=new CaseDraft();d.version=((Number)state.get("version")).intValue();
        for(Map<String,Object> row:db.queryForList("SELECT CAST(id AS CHAR) id,process_name name FROM case_desgin_process WHERE case_id=? AND is_delete=0 ORDER BY process_number,id",id))d.scenes.add(json.convertValue(row,CaseDraft.Scene.class));
        if(stage<0||stage>=d.scenes.size())return d;
        for(Map<String,Object> row:db.queryForList("SELECT CAST(id AS CHAR) id,score_type dimension,score_item_name name,CAST(score_value AS CHAR) value,process_stage stage,score_detail detail,full_score_condition full,some_score_condition partial,zero_score_condition zero,safety_critical safetyCritical FROM case_design_score_item WHERE case_id=? AND process_stage=? AND is_delete=0 ORDER BY id",id,String.valueOf(stage+1)))d.scores.add(json.convertValue(row,CaseDraft.Score.class));
        if(d.scores.isEmpty())return d;
        if(hasExams)for(Map<String,Object> row:db.queryForList("SELECT CAST(body_second_item_id AS CHAR) itemId,body_value value FROM body_item_value WHERE case_id=? AND is_delete=0 ORDER BY id",id))d.bodyValues.add(json.convertValue(row,CaseDraft.BodyValue.class));
        if(hasReports)d.scenes.get(stage).reports=reports.loadForEvaluation(d.scenes.get(stage).id,viewed);
        return d;
    }
    private long insert(String sql,Object... values) {
        KeyHolder keys=new GeneratedKeyHolder();
        db.update(c-> {
            PreparedStatement s=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);for(int i=0;i<values.length;i++)s.setObject(i+1,values[i]);return s;
        }
        ,keys);
        return keys.getKey().longValue();
    }
    private Object decimal(String v) {
        return v==null||v.isEmpty()?null:new java.math.BigDecimal(v);
    }
    public long save(long owner,Long id,CaseDraft d) {
        Object oldPatient=null;
        if(id!=null) {
            if(d.identityVersion!=1) throw new ApiException(409,"CASE_RELOAD_REQUIRED","保存方式已升级，请刷新页面并重新打开案例后编辑");
            Map<String,Object> current=require(owner,id,true);
            oldPatient=current.get("patientId");
            if(((Number)current.get("version")).intValue()!=d.version)throw new ApiException(409,"CASE_CHANGED","案例已被修改，请重新打开后编辑");
        }
        CaseDraft.Patient p=d.patient;
        long patientId;
        if(oldPatient==null) {
            patientId=insert("INSERT INTO case_design_patient_info(create_time,update_time,patient_name,patient_age,patient_gender,patient_height,patient_weight,patient_nationality,patient_profession,patient_marita_status,patient_current_residence,patient_photo,patient_chief_complaint,patient_background,patient_information,patient_history_illness,patient_history_past,patient_person_history,patient_history_family,patient_history_allergies) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", BeijingTime.now(), BeijingTime.now(),p.name,p.age,p.gender,decimal(p.height),decimal(p.weight),p.nationality,p.profession,p.maritalStatus,p.residence,p.photo,p.complaint,p.background,p.information,p.illnessHistory,p.pastHistory,p.personalHistory,p.familyHistory,p.allergyHistory);
        } else {
            patientId=((Number)oldPatient).longValue();
            // Refuse shared legacy patient rows rather than modifying another case's patient.
            if(db.queryForObject("SELECT COUNT(*) FROM case_desing_info WHERE patient_info_id=? AND id<>? AND is_delete=0",Long.class,patientId,id)>0)
                throw new ApiException(409,"SHARED_PATIENT","患者资料被其他案例共用，无法直接修改");
            db.update("UPDATE case_design_patient_info SET update_time=?,patient_name=?,patient_age=?,patient_gender=?,patient_height=?,patient_weight=?,patient_nationality=?,patient_profession=?,patient_marita_status=?,patient_current_residence=?,patient_photo=?,patient_chief_complaint=?,patient_background=?,patient_information=?,patient_history_illness=?,patient_history_past=?,patient_person_history=?,patient_history_family=?,patient_history_allergies=? WHERE id=? AND is_delete=0",BeijingTime.now(),p.name,p.age,p.gender,decimal(p.height),decimal(p.weight),p.nationality,p.profession,p.maritalStatus,p.residence,p.photo,p.complaint,p.background,p.information,p.illnessHistory,p.pastHistory,p.personalHistory,p.familyHistory,p.allergyHistory,patientId);
        }
        CaseDraft.Info i=d.info;
        if(id==null)id=insert("INSERT INTO case_desing_info(create_time,update_time,case_name,associate_project,case_type,illness_name,case_keyword,teaching_objectives,case_overview,estimated_duration,over_image_url,patient_info_id,create_user_id) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)", BeijingTime.now(), BeijingTime.now(),i.name,i.subject,i.type,i.diagnosis,i.keywords,i.objectives,i.overview,i.duration,i.cover,patientId,owner);
        else {
            db.update("UPDATE case_desing_info SET update_time=?,case_name=?,associate_project=?,case_type=?,illness_name=?,case_keyword=?,teaching_objectives=?,case_overview=?,estimated_duration=?,over_image_url=?,patient_info_id=?,version=version+1 WHERE id=? AND create_user_id=? AND is_delete=0",BeijingTime.now(),i.name,i.subject,i.type,i.diagnosis,i.keywords,i.objectives,i.overview,i.duration,i.cover,patientId,id,owner);
        }
        ChildRows scenes=new ChildRows(db,"case_desgin_process","case_id",id);
        int order=0;
        for(CaseDraft.Scene scene:d.scenes) {
            long sceneId=scenes.put(scene.id,"process_name,process_number,scene_name,scene_image_url,patient_status,patient_opening_remarks,teaching_aim",scene.name,++order,scene.name,scene.image,scene.status,scene.opening,scene.teaching);
            reports.save(sceneId,scene.reports);
        }
        for(String removed:scenes.removed()) reports.deleteScene(Long.parseLong(removed));
        scenes.finish();
        ChildRows scores=new ChildRows(db,"case_design_score_item","case_id",id);
        for(CaseDraft.Score score:d.scores) scores.put(score.id,"score_type,score_item_name,score_value,process_stage,score_detail,full_score_condition,some_score_condition,zero_score_condition,safety_critical",score.dimension,score.name,new java.math.BigDecimal(score.value),String.valueOf(score.stage),score.detail,score.full,score.partial,score.zero,score.safetyCritical);
        scores.finish();
        // Body values have a natural identity: case + dictionary item.
        Map<String,String> bodyIds=new HashMap<>();
        for(Map<String,Object> row:db.queryForList("SELECT CAST(id AS CHAR) id,CAST(body_second_item_id AS CHAR) itemId FROM body_item_value WHERE case_id=? AND is_delete=0 ORDER BY id",id))
            bodyIds.putIfAbsent((String)row.get("itemId"),(String)row.get("id"));
        ChildRows bodies=new ChildRows(db,"body_item_value","case_id",id);
        Set<String> bodyItems=new HashSet<>();
        for(CaseDraft.BodyValue body:d.bodyValues) {
            if(!bodyItems.add(body.itemId)) throw new ApiException(400,"INVALID_CHILD_ID","体检项目重复");
            bodies.put(bodyIds.get(body.itemId),"body_second_item_id,body_value",Long.parseLong(body.itemId),body.value);
        }
        bodies.finish();
        return id;
    }
    private void clearChildren(long id) {
        reports.deleteCase(id);
        db.update("UPDATE case_desgin_process SET update_time=?,is_delete=1 WHERE case_id=? AND is_delete=0",BeijingTime.now(),id);
        db.update("UPDATE case_design_score_item SET is_delete=1 WHERE case_id=? AND is_delete=0",id);
        db.update("UPDATE body_item_value SET update_time=?,is_delete=1 WHERE case_id=? AND is_delete=0",BeijingTime.now(),id);
    }
    public void delete(long owner,long id) {
        Map<String,Object> c=require(owner,id,true);
        // Binding creation also locks this case; use a current read to see committed references.
        if(!db.queryForList("SELECT id FROM exam_info WHERE case_id=? AND is_delete=0 LIMIT 1 FOR UPDATE",id).isEmpty()
            ||!db.queryForList("SELECT id FROM exam_attempt WHERE case_id=? AND is_delete=0 LIMIT 1 FOR UPDATE",id).isEmpty())
            throw new ApiException(409,"CASE_REFERENCED_BY_EXAM","案例已被考试引用，不能删除，以保留考试及历史答卷");
        db.update("UPDATE case_desing_info SET update_time=?,is_delete=1,version=version+1 WHERE id=? AND create_user_id=? AND is_delete=0",BeijingTime.now(),id,owner);
        clearChildren(id);
        Object patient=c.get("patientId");
        if(patient!=null)db.update("UPDATE case_design_patient_info p SET update_time=?,is_delete=1 WHERE id=? AND NOT EXISTS(SELECT 1 FROM case_desing_info c WHERE c.patient_info_id=p.id AND c.is_delete=0)",BeijingTime.now(),patient);
    }
    public void publish(long owner,long id,int version,boolean published) {
        require(owner,id,true);
        if(db.update("UPDATE case_desing_info SET update_time=?,is_public=?,version=version+1 WHERE id=? AND create_user_id=? AND is_delete=0 AND version=?",BeijingTime.now(),published?1:0,id,owner,version)!=1)throw new ApiException(409,"CASE_CHANGED","案例已被修改，请刷新后重试");
    }
}
