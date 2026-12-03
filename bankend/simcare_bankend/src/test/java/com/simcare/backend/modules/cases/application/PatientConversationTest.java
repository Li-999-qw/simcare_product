package com.simcare.backend.modules.cases.application;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.simcare.backend.modules.cases.dto.CaseDraft;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class PatientConversationTest {
 @Test void dischargeDoesNotLeakStandardDiagnosisAndRequiresTeachBack()throws Exception{
  CaseDraft d=new CaseDraft();d.info.diagnosis="标准答案疾病";for(int i=0;i<4;i++)d.scenes.add(new CaseDraft.Scene());d.scenes.get(3).status="标准答案疾病，症状改善";
  java.util.Map<String,Object> ward=new java.util.LinkedHashMap<>();ward.put("diagnosis","病因待排");
  String prompt=new PatientConversationService(null,null,new ObjectMapper(),null,null,null).dischargePrompt(d,ward);
  assertTrue(prompt.contains("病因待排"));assertTrue(prompt.contains("复述"));assertFalse(prompt.contains("标准答案疾病"));assertTrue(prompt.contains("症状改善"));
 }
 @Test void usesCliniciansRecordedDiagnosisAndPlanInsteadOfCaseAnswer()throws Exception{
  CaseDraft draft=new CaseDraft();draft.info.diagnosis="高原肺水肿";draft.info.overview="标准答案高原肺水肿";draft.scenes.add(new CaseDraft.Scene());CaseDraft.Scene second=new CaseDraft.Scene();second.name="介入治疗";second.status="高原肺水肿，呼吸困难";draft.scenes.add(second);
  java.util.Map<String,Object> clinical=new java.util.LinkedHashMap<>();clinical.put("医生填写的临床诊断","");clinical.put("医生填写的诊疗计划","进一步检查明确病因");clinical.put("医生开具的有效处置及药物医嘱",java.util.Arrays.asList("吸氧"));
  PatientConversationService service=new PatientConversationService(null,null,new ObjectMapper(),null,null,null);
  String prompt=service.interventionPrompt(draft,clinical);assertFalse(prompt.contains("高原肺水肿"));assertTrue(prompt.contains("进一步检查明确病因"));assertTrue(prompt.contains("吸氧"));assertTrue(prompt.contains("呼吸困难"));
  clinical.put("医生填写的临床诊断","肺部感染待排");assertTrue(service.interventionPrompt(draft,clinical).contains("肺部感染待排"));assertFalse(service.interventionPrompt(draft,clinical).contains("高原肺水肿"));
 }
 @Test void retryReturnsSameSpeechWithoutAdvancingConcernState()throws Exception{
  CaseService cases=mock(CaseService.class);InterventionDialogue stateStore=mock(InterventionDialogue.class);
  com.simcare.backend.modules.cases.mapper.PromptLogRepository logs=mock(com.simcare.backend.modules.cases.mapper.PromptLogRepository.class);
  CaseDraft draft=new CaseDraft();draft.scenes.add(new CaseDraft.Scene());draft.scenes.add(new CaseDraft.Scene());
  com.simcare.backend.modules.auth.entity.User user=new com.simcare.backend.modules.auth.entity.User();user.id=1L;
  when(cases.detail(user,2L)).thenReturn(draft);
  PatientConversationService.Conversation request=new PatientConversationService.Conversation();request.stageIndex=1;request.attemptKey="00000000-0000-0000-0000-000000000001";request.question="还有问题吗？";
  ObjectMapper json=new ObjectMapper();InterventionDialogue.State state=new InterventionDialogue.State();state.ended=true;state.rounds=3;state.lastAnswer="暂时没有其他问题了。";state.lastRequest=java.util.UUID.nameUUIDFromBytes(json.writeValueAsBytes(request)).toString();
  when(stateStore.key(1L,2L,draft.version,request.attemptKey)).thenReturn("test-key");when(stateStore.load("test-key")).thenReturn(state);
  PatientConversationService service=new PatientConversationService(cases,logs,json,null,stateStore,null);
  assertEquals(state.lastAnswer,service.reply(user,2L,request));assertEquals(3,state.rounds);verifyNoInteractions(logs);verify(stateStore,never()).save(anyString(),any());
 }
 @Test void promptUsesOnlyFirstStageAndPatientContext() throws Exception {
  CaseDraft d=new CaseDraft();d.patient.name="模拟患者";d.patient.illnessHistory="持续两天";d.info.overview="案例背景";
  CaseDraft.Scene first=new CaseDraft.Scene();first.name="接诊";first.status="第一阶段病情";first.teaching="隐藏教学答案";d.scenes.add(first);
  CaseDraft.Scene second=new CaseDraft.Scene();second.status="未来阶段秘密";d.scenes.add(second);
  String prompt=new PatientConversationService(null,null,new ObjectMapper(),null,null,null).prompt(d);
  assertTrue(prompt.startsWith("你扮演以下虚构教学病例中的患者模拟患者，用户扮演医生。"));
  assertTrue(prompt.contains("【扮演规则】"));assertTrue(prompt.contains("【固定人设与病例】"));
  assertTrue(prompt.contains("不因对话轮次增加而自行加重"));assertTrue(prompt.contains("不强行把话题拉回疾病"));assertTrue(prompt.contains("未设定的重要医学信息不编造"));
  assertTrue(prompt.contains("持续两天"));assertTrue(prompt.contains("第一阶段病情"));assertFalse(prompt.contains("隐藏教学答案"));assertFalse(prompt.contains("未来阶段秘密"));
  String next=new PatientConversationService(null,null,new ObjectMapper(),null,null,null).prompt(d,1);assertTrue(next.contains("未来阶段秘密"));assertFalse(next.contains("第一阶段病情"));
  assertTrue(next.contains("由患者主导"));assertTrue(next.contains("不得重复已问的问题"));assertFalse(next.contains("隐藏教学答案"));
 }
 @Test void suppressesRepeatedPatientQuestions(){
  assertTrue(PatientConversationService.repeatsQuestion("医生，为什么需要介入治疗？",java.util.Arrays.asList("医生，为什么需要介入治疗？")));
  assertFalse(PatientConversationService.repeatsQuestion("术后多久可以下床？",java.util.Arrays.asList("医生，为什么需要介入治疗？")));
 }
}
