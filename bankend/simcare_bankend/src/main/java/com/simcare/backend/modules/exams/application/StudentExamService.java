package com.simcare.backend.modules.exams.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.application.*;
import com.simcare.backend.modules.cases.dto.*;
import com.simcare.backend.modules.cases.mapper.*;
import com.simcare.backend.modules.exams.mapper.StudentExamRepository;
import com.simcare.backend.platform.time.BeijingTime;
import com.simcare.backend.platform.web.ApiException;
import java.util.*;
import java.time.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class StudentExamService {
 private final StudentExamRepository exams;
 private final CaseRepository cases;
 private final PracticeService practices;
 private final PracticeFeedbackRepository feedback;
 private final ObjectMapper json;
 private final PatientConversationService chat;
 private final PatientSpeechService speech;
 private final CaseMediaService media;
 private final MedicineRepository medicines;
 public StudentExamService(StudentExamRepository exams,CaseRepository cases,PracticeService practices,PracticeFeedbackRepository feedback,ObjectMapper json,PatientConversationService chat,PatientSpeechService speech,CaseMediaService media,MedicineRepository medicines){this.exams=exams;this.cases=cases;this.practices=practices;this.feedback=feedback;this.json=json;this.chat=chat;this.speech=speech;this.media=media;this.medicines=medicines;}
 private void student(User u){if(u.deleted||u.permissionId!=100)throw new ApiException(403,"STUDENT_REQUIRED","仅学生可参加考试");}
 private long number(Map<String,Object> row,String key){return ((Number)row.get(key)).longValue();}
 private LocalDateTime dateTime(Object value){return value instanceof LocalDateTime?(LocalDateTime)value:((java.sql.Timestamp)value).toLocalDateTime();}
 private LocalDateTime time(Map<String,Object> row,String key){return dateTime(row.get(key));}
 private CaseDraft snapshot(Map<String,Object> a){try{return json.readValue(String.valueOf(a.get("case_snapshot")),CaseDraft.class);}catch(Exception e){throw new ApiException(500,"EXAM_SNAPSHOT","考试资料读取失败");}}
 public Map<String,Object> results(User u){student(u);return exams.results(u.id);}
 public Map<String,Object> list(User u,String keyword,int page,int size){return list(u,keyword,page,size,"");}
 public Map<String,Object> list(User u,String keyword,int page,int size,String status){
  student(u);if(page<1||size<1||size>100||keyword.length()>100||!Arrays.asList("","AVAILABLE","IN_PROGRESS","COMPLETED","EXPIRED").contains(status))throw new ApiException(400,"INVALID_QUERY","查询条件不正确");
  return exams.list(u.id,keyword.trim(),page,size,status);
 }
 private String status(Map<String,Object> a){return "COMPLETED".equals(a.get("status"))?"COMPLETED":!BeijingTime.now().isBefore(time(a,"deadline_at"))?"EXPIRED":"IN_PROGRESS";}
 @Transactional(rollbackFor=Exception.class)
 public Map<String,Object> start(User u,long exam){
  student(u);Map<String,Object> e=exams.exam(u.id,exam,true);Map<String,Object> a=exams.attempt(u.id,exam,true);
  if(a==null){
   LocalDateTime now=BeijingTime.now(),end=((java.sql.Date)e.get("end_date")).toLocalDate().plusDays(1).atStartOfDay();
   if(!now.isBefore(end))throw new ApiException(409,"EXAM_EXPIRED","考试已截止");
   long caseId=number(e,"case_id"),owner=number(e,"create_user_id");CaseDraft draft=cases.detail(owner,caseId);
   if(draft.scenes.isEmpty())throw new ApiException(409,"EXAM_NOT_READY","考试案例尚未配置阶段");
   LocalDateTime deadline=now.plusMinutes(number(e,"duration_minutes"));if(deadline.isAfter(end))deadline=end;
   try{exams.start(u.id,exam,caseId,owner,json.writeValueAsString(draft),UUID.randomUUID().toString(),now,deadline);}catch(java.io.IOException ex){throw new ApiException(500,"EXAM_SNAPSHOT","考试初始化失败");}
   a=exams.attempt(u.id,exam,false);
  }
  return session(a);
 }
 private Map<String,Object> session(Map<String,Object> a){Map<String,Object> r=new LinkedHashMap<>();r.put("caseId",String.valueOf(a.get("case_id")));r.put("attemptKey",a.get("attempt_key"));r.put("nextStage",a.get("next_stage"));r.put("practiceId",a.get("practice_id")==null?null:String.valueOf(a.get("practice_id")));r.put("status",status(a));r.put("remainingSeconds",Math.max(0,Duration.between(BeijingTime.now(),time(a,"deadline_at")).getSeconds()));return r;}
 private Map<String,Object> access(User u,long exam,Long caseId,boolean writing,boolean lock){
  student(u);exams.exam(u.id,exam,false);Map<String,Object>a=exams.attempt(u.id,exam,lock);
  if(a==null||(caseId!=null&&number(a,"case_id")!=caseId))throw new ApiException(404,"EXAM_ATTEMPT_NOT_FOUND","请从我的考试进入考试");
  if(writing&&!"IN_PROGRESS".equals(status(a)))throw new ApiException(409,"EXAM_CLOSED","考试已结束，不能继续作答");return a;
 }
 public Map<String,Object> detail(User u,long exam,long caseId){
  Map<String,Object>a=access(u,exam,caseId,false,false);CaseDraft d=snapshot(a);d.scores.clear();d.bodyValues.clear();
  d.info.diagnosis="";d.info.keywords="";d.info.objectives="";
  d.patient.information="";d.patient.illnessHistory="";d.patient.pastHistory="";d.patient.personalHistory="";d.patient.familyHistory="";d.patient.allergyHistory="";
  for(CaseDraft.Scene s:d.scenes){s.teaching="";s.status="";List<ReportDraft> reports=new ArrayList<>();for(ReportDraft r:s.reports){ReportDraft safe=new ReportDraft();safe.kind=r.kind;safe.title=r.title;safe.exam=r.exam;safe.department=r.department;reports.add(safe);}s.reports=reports;}
  Map<String,Object> r=new LinkedHashMap<>();r.put("draft",d);r.put("session",session(a));return r;
 }
 public Map<String,Object> metadata(User u,long exam){access(u,exam,null,false,false);List<Map<String,Object>> body=cases.bodyItems();for(Map<String,Object> b:body)b.remove("defaultValue");return Collections.singletonMap("bodyItems",body);}
 private void stage(Map<String,Object>a,int index){if(index!=((Number)a.get("next_stage")).intValue())throw new ApiException(409,"EXAM_STAGE","请在当前考试阶段作答");}
 public String conversation(User u,long exam,long caseId,PatientConversationService.Conversation r){Map<String,Object>a=access(u,exam,caseId,true,false);stage(a,r.stageIndex);r.attemptKey=a.get("attempt_key").toString();return chat.reply(u,caseId,r,snapshot(a));}
 public Map<String,String> speech(User u,long exam,long caseId,PatientSpeechService.SpeechRequest r){return speech.speak(u,r,snapshot(access(u,exam,caseId,true,false)));}
 @Transactional(rollbackFor=Exception.class)
 public Map<String,Object> submit(User u,long exam,long caseId,PracticeSubmission r){
  Map<String,Object>a=access(u,exam,caseId,false,true);
  // Allow replay of an already saved stage after a lost response, but never new work after the deadline.
  int next=((Number)a.get("next_stage")).intValue();if(r.stageIndex>=next){if(!"IN_PROGRESS".equals(status(a)))throw new ApiException(409,"EXAM_CLOSED","考试已结束，不能继续作答");stage(a,r.stageIndex);}
  r.attemptKey=a.get("attempt_key").toString();CaseDraft d=snapshot(a);
  Map<String,Object> saved=practices.submitSnapshot(u,caseId,r,d);
  if(r.stageIndex<next){saved.put("nextStage",next);saved.put("completed","COMPLETED".equals(a.get("status")));return saved;}
  boolean done=((Number)saved.get("nextStage")).intValue()>=Math.min(4,d.scenes.size());
  exams.submitted(number(a,"id"),Long.parseLong(saved.get("practiceId").toString()),done,BeijingTime.now());saved.put("completed",done);return saved;
 }
 public Object feedback(User u,long exam,long caseId,long practice){Map<String,Object>a=access(u,exam,caseId,false,false);if("IN_PROGRESS".equals(status(a))||a.get("practice_id")==null||number(a,"practice_id")!=practice)throw new ApiException(403,"EXAM_FEEDBACK","考试结束后可查看本次成绩");return feedback.read(u.id,caseId,practice);}
 public Object medicine(User u,long exam,String keyword){access(u,exam,null,true,false);if(keyword.length()>100)throw new ApiException(400,"INVALID_QUERY","检索内容过长");return medicines.search(keyword.trim());}
 public Object report(User u,long exam,long caseId,int index){Map<String,Object>a=access(u,exam,caseId,true,false);CaseDraft d=snapshot(a);int current=((Number)a.get("next_stage")).intValue();if(current>=d.scenes.size()||index<0||index>=d.scenes.get(current).reports.size())throw new ApiException(404,"REPORT_NOT_FOUND","报告不存在");return d.scenes.get(current).reports.get(index);}
 public Object examine(User u,long exam,long caseId,List<String> ids){Map<String,Object>a=access(u,exam,caseId,true,false);stage(a,0);if(ids==null||ids.size()>500)throw new ApiException(400,"INVALID_QUERY","查体项目不正确");CaseDraft d=snapshot(a);Map<String,String> values=new HashMap<>();for(CaseDraft.BodyValue v:d.bodyValues)values.put(v.itemId,v.value);List<Map<String,Object>> results=new ArrayList<>();for(Map<String,Object>b:cases.bodyItems())if(ids.contains(String.valueOf(b.get("id")))){Map<String,Object> r=new LinkedHashMap<>();r.put("name",b.get("name"));r.put("value",values.containsKey(String.valueOf(b.get("id")))?values.get(String.valueOf(b.get("id"))):b.get("defaultValue"));results.add(r);}return results;}
 public Object file(User u,long exam,String key,boolean report){
  Map<String,Object>a=access(u,exam,null,false,false);CaseDraft d=snapshot(a);boolean allowed=!report&&(key.equals(d.info.cover)||key.equals(d.patient.photo));
  for(CaseDraft.Scene s:d.scenes){if(!report&&key.equals(s.image))allowed=true;if(report)for(ReportDraft r:s.reports){for(ReportDraft.Asset asset:r.images)if(key.equals(asset.key))allowed=true;for(ReportDraft.Series series:r.series)for(ReportDraft.Asset asset:series.files)if(key.equals(asset.key))allowed=true;}}
  if(!allowed)throw new ApiException(404,"MEDIA_NOT_FOUND","文件不存在");return report?new ReportFiles().read(number(a,"case_owner_id"),key):media.read(number(a,"case_owner_id"),key);
 }
}

