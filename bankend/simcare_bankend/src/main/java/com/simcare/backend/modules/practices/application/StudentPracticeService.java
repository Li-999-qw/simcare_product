package com.simcare.backend.modules.practices.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.application.*;
import com.simcare.backend.modules.cases.dto.*;
import com.simcare.backend.modules.cases.mapper.*;
import com.simcare.backend.modules.practices.mapper.StudentPracticeRepository;
import com.simcare.backend.platform.time.BeijingTime;
import com.simcare.backend.platform.web.ApiException;
import java.util.*;
import java.time.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentPracticeService {
 @org.springframework.beans.factory.annotation.Autowired private SeniorConsultationService senior;
 public String consult(User u,long sessionId,long caseId,SeniorConsultationService.Request request){Map<String,Object>a=access(u,sessionId,caseId,true,false);stage(a,request.snapshot.stageIndex);return senior.reply(u,request,snapshot(a));}

 private final StudentPracticeRepository sessions;
 private final CaseRepository cases;
 private final PracticeService practices;
 private final PracticeFeedbackRepository feedback;
 private final ObjectMapper json;
 private final PatientConversationService chat;
 private final PatientSpeechService speech;
 private final CaseMediaService media;
 private final MedicineRepository medicines;
 private final PracticeEvaluationService evaluation;
 public StudentPracticeService(StudentPracticeRepository sessions,CaseRepository cases,PracticeService practices,PracticeFeedbackRepository feedback,ObjectMapper json,PatientConversationService chat,PatientSpeechService speech,CaseMediaService media,MedicineRepository medicines,PracticeEvaluationService evaluation){this.evaluation=evaluation;this.sessions=sessions;this.cases=cases;this.practices=practices;this.feedback=feedback;this.json=json;this.chat=chat;this.speech=speech;this.media=media;this.medicines=medicines;}
 private void student(User u){if(u.deleted||u.permissionId!=100)throw new ApiException(403,"STUDENT_REQUIRED","仅学生可参加练习");}
 private long number(Map<String,Object> row,String key){return ((Number)row.get(key)).longValue();}
 private CaseDraft snapshot(Map<String,Object> a){try{return json.readValue(String.valueOf(a.get("case_snapshot")),CaseDraft.class);}catch(Exception e){throw new ApiException(500,"STUDENT_PRACTICE_SNAPSHOT","练习资料读取失败");}}
 public Map<String,Object> list(User u,String keyword,int page,int size){student(u);if(page<1||size<1||size>30||keyword.length()>100)throw new ApiException(400,"INVALID_QUERY","查询条件不正确");return sessions.list(u.id,keyword.trim(),page,size);}
 private String status(Map<String,Object>a){return a.get("status").toString();}
 @Transactional(rollbackFor=Exception.class)
 public Map<String,Object> start(User u,long caseId){
  student(u);sessions.lockStudent(u.id);Map<String,Object> c=sessions.allowed(u.id,caseId);Map<String,Object> existing=sessions.latest(u.id,caseId);long id;
  if(existing!=null)id=number(existing,"id");else{long owner=number(c,"create_user_id");CaseDraft d=cases.detail(owner,caseId);if(d.scenes.isEmpty())throw new ApiException(409,"PRACTICE_NOT_READY","案例尚未配置场景");try{id=sessions.start(u.id,caseId,owner,json.writeValueAsString(d),UUID.randomUUID().toString(),BeijingTime.now());}catch(java.io.IOException e){throw new ApiException(500,"PRACTICE_SNAPSHOT","练习初始化失败");}}
  return session(sessions.session(u.id,id,false));
 }
 private Map<String,Object> session(Map<String,Object>a){Map<String,Object> r=new LinkedHashMap<>();r.put("sessionId",String.valueOf(a.get("id")));r.put("caseId",String.valueOf(a.get("case_id")));r.put("attemptKey",a.get("attempt_key"));r.put("nextStage",a.get("next_stage"));r.put("practiceId",a.get("practice_id")==null?null:String.valueOf(a.get("practice_id")));r.put("status",status(a));return r;}
 private Map<String,Object> access(User u,long id,Long caseId,boolean writing,boolean lock){student(u);Map<String,Object>a=sessions.session(u.id,id,lock);sessions.allowed(u.id,number(a,"case_id"));if(caseId!=null&&number(a,"case_id")!=caseId)throw new ApiException(404,"PRACTICE_CASE_NOT_FOUND","练习与案例不匹配");if(writing&&!"IN_PROGRESS".equals(status(a)))throw new ApiException(409,"PRACTICE_FINISHED","本次练习已结束，请返回我的练习重新开始");return a;}
 public Object cover(User u,long caseId){student(u);Map<String,Object> c=sessions.allowed(u.id,caseId);String key=Objects.toString(c.get("cover"),"");return key.isEmpty()?"":media.read(number(c,"create_user_id"),key);}
 public Map<String,Object> detail(User u,long sessionId,long caseId){
  Map<String,Object>a=access(u,sessionId,caseId,false,false);CaseDraft d=snapshot(a);d.scores.clear();d.bodyValues.clear();
  d.info.diagnosis="";d.info.keywords="";d.info.objectives="";
  d.patient.information="";d.patient.illnessHistory="";d.patient.pastHistory="";d.patient.personalHistory="";d.patient.familyHistory="";d.patient.allergyHistory="";
  for(CaseDraft.Scene s:d.scenes){s.teaching="";s.status="";List<ReportDraft> reports=new ArrayList<>();for(ReportDraft r:s.reports){ReportDraft safe=new ReportDraft();safe.kind=r.kind;safe.title=r.title;safe.exam=r.exam;safe.department=r.department;reports.add(safe);}s.reports=reports;}
  Map<String,Object> r=new LinkedHashMap<>();r.put("draft",d);r.put("session",session(a));return r;
 }
 public Map<String,Object> metadata(User u,long sessionId){access(u,sessionId,null,false,false);List<Map<String,Object>> body=cases.bodyItems();for(Map<String,Object> b:body)b.remove("defaultValue");return Collections.singletonMap("bodyItems",body);}
 private void stage(Map<String,Object>a,int index){if(index!=((Number)a.get("next_stage")).intValue())throw new ApiException(409,"STUDENT_PRACTICE_STAGE","请在当前练习阶段作答");}
 public String conversation(User u,long sessionId,long caseId,PatientConversationService.Conversation r){Map<String,Object>a=access(u,sessionId,caseId,true,false);stage(a,r.stageIndex);r.attemptKey=a.get("attempt_key").toString();return chat.reply(u,caseId,r,snapshot(a));}
 public Map<String,String> speech(User u,long sessionId,long caseId,PatientSpeechService.SpeechRequest r){return speech.speak(u,r,snapshot(access(u,sessionId,caseId,true,false)));}
 @Transactional(rollbackFor=Exception.class)
 public Map<String,Object> submit(User u,long sessionId,long caseId,PracticeSubmission r){
  Map<String,Object>a=access(u,sessionId,caseId,false,true);
  // Allow an identical saved-stage request to be retried after a lost response.
  int next=((Number)a.get("next_stage")).intValue();if(r.stageIndex>=next){if(!"IN_PROGRESS".equals(status(a)))throw new ApiException(409,"STUDENT_PRACTICE_CLOSED","练习已结束，不能继续作答");stage(a,r.stageIndex);}
  r.attemptKey=a.get("attempt_key").toString();CaseDraft d=snapshot(a);
  Map<String,Object> saved=practices.submitSnapshot(u,caseId,r,d);
  if(r.stageIndex<next){saved.put("nextStage",next);saved.put("completed","COMPLETED".equals(a.get("status")));return saved;}
  boolean done=((Number)saved.get("nextStage")).intValue()>=Math.min(4,d.scenes.size());
  sessions.submitted(number(a,"id"),Long.parseLong(saved.get("practiceId").toString()),done,BeijingTime.now());saved.put("completed",done);return saved;
 }
 public Object feedback(User u,long sessionId,long caseId,long practice){Map<String,Object>a=access(u,sessionId,caseId,false,false);if("IN_PROGRESS".equals(status(a))||a.get("practice_id")==null||number(a,"practice_id")!=practice)throw new ApiException(403,"STUDENT_PRACTICE_FEEDBACK","练习结束后可查看本次成绩");return feedback.read(u.id,caseId,practice);}
 public Object evaluate(User u,long sessionId,long caseId,PracticeEvaluationRequest request){Map<String,Object>a=access(u,sessionId,caseId,true,false);stage(a,request.stageIndex);return evaluation.evaluate(u,caseId,request,snapshot(a));}
 public Object medicine(User u,long sessionId,String keyword){access(u,sessionId,null,true,false);if(keyword.length()>100)throw new ApiException(400,"INVALID_QUERY","检索内容过长");return medicines.search(keyword.trim());}
 public Object report(User u,long sessionId,long caseId,int index){Map<String,Object>a=access(u,sessionId,caseId,true,false);CaseDraft d=snapshot(a);int current=((Number)a.get("next_stage")).intValue();if(current>=d.scenes.size()||index<0||index>=d.scenes.get(current).reports.size())throw new ApiException(404,"REPORT_NOT_FOUND","报告不存在");return d.scenes.get(current).reports.get(index);}
 public Object examine(User u,long sessionId,long caseId,List<String> ids){Map<String,Object>a=access(u,sessionId,caseId,true,false);stage(a,0);if(ids==null||ids.size()>500)throw new ApiException(400,"INVALID_QUERY","查体项目不正确");CaseDraft d=snapshot(a);Map<String,String> values=new HashMap<>();for(CaseDraft.BodyValue v:d.bodyValues)values.put(v.itemId,v.value);List<Map<String,Object>> results=new ArrayList<>();for(Map<String,Object>b:cases.bodyItems())if(ids.contains(String.valueOf(b.get("id")))){Map<String,Object> r=new LinkedHashMap<>();r.put("name",b.get("name"));r.put("value",values.containsKey(String.valueOf(b.get("id")))?values.get(String.valueOf(b.get("id"))):b.get("defaultValue"));results.add(r);}return results;}
 public Object file(User u,long sessionId,String key,boolean report){
  Map<String,Object>a=access(u,sessionId,null,false,false);CaseDraft d=snapshot(a);boolean allowed=!report&&(key.equals(d.info.cover)||key.equals(d.patient.photo));
  for(CaseDraft.Scene s:d.scenes){if(!report&&key.equals(s.image))allowed=true;if(report)for(ReportDraft r:s.reports){for(ReportDraft.Asset asset:r.images)if(key.equals(asset.key))allowed=true;for(ReportDraft.Series series:r.series)for(ReportDraft.Asset asset:series.files)if(key.equals(asset.key))allowed=true;}}
  if(!allowed)throw new ApiException(404,"MEDIA_NOT_FOUND","文件不存在");return report?new ReportFiles().read(number(a,"case_owner_id"),key):media.read(number(a,"case_owner_id"),key);
 }
}

