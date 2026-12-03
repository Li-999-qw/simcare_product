package com.simcare.backend.modules.cases.application;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.simcare.backend.modules.cases.dto.*;
import com.simcare.backend.modules.auth.entity.User;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class PracticeEvaluationTest {
 private final ObjectMapper json=new ObjectMapper();
 private final PracticeEvaluationService service=new PracticeEvaluationService(null,null,null,json,null);
 private CaseDraft draft(){CaseDraft d=new CaseDraft();CaseDraft.Scene scene=new CaseDraft.Scene();scene.id="10";scene.name="接诊";scene.teaching="无关教学内容";d.scenes.add(scene);CaseDraft.Score s=new CaseDraft.Score();s.id="5";s.name="主诉采集";s.value="5";s.stage=1;s.detail="询问不适部位";d.scores.add(s);return d;}
 @Test void sendsOnlyActualActionsAndRelevantFields()throws Exception{
  CaseDraft d=draft();PracticeEvaluationRequest r=new PracticeEvaluationRequest();r.notes.put("complaint","胸痛");r.notes.put("orders","不应重复发送的汇总");r.notes.put("handoff","无关内容");
  PracticeSubmission.Dialogue turn=new PracticeSubmission.Dialogue();turn.question="哪里痛？";turn.answer="胸口痛";r.dialogues.add(turn);
  Map<String,Object> deleted=new HashMap<>();deleted.put("isDelete",true);deleted.put("name","已删除药物");r.orders.add(deleted);
  ReportDraft report=new ReportDraft();report.title="胸部CT";report.kind="check";report.conclusion="未查看的报告结果";d.scenes.get(0).reports.add(report);r.applied.add(0);
  String text=json.writeValueAsString(service.context(d,r,d.scores,Collections.emptyList()));
  assertTrue(text.contains("哪里痛？"));assertTrue(text.contains("已申请，未查看"));assertFalse(text.contains("未查看的报告结果"));assertFalse(text.contains("无关"));assertFalse(text.contains("已删除药物"));assertFalse(text.contains("不应重复"));
  r.viewedReports.add(0);text=json.writeValueAsString(service.context(d,r,d.scores,Collections.emptyList()));assertTrue(text.contains("未查看的报告结果"));
 }
 @Test void excludesIndividualLabRowsButKeepsReportAndUserConclusion()throws Exception{
  CaseDraft d=draft();PracticeEvaluationRequest r=new PracticeEvaluationRequest();ReportDraft report=new ReportDraft();report.title="血常规";report.kind="test";ReportDraft.Item item=new ReportDraft.Item();item.name="不应传出的逐项指标";item.result="123";report.rows.add(item);d.scenes.get(0).reports.add(report);r.applied.add(0);r.viewedReports.add(0);r.notes.put("auxiliary","考虑贫血");
  String text=json.writeValueAsString(service.context(d,r,d.scores,Collections.emptyList()));assertTrue(text.contains("血常规"));assertTrue(text.contains("考虑贫血"));assertFalse(text.contains("不应传出"));assertFalse(text.contains("123"));
 }
 @Test void validatesEveryItemAndEvidenceAndCalculatesTotal()throws Exception{
  CaseDraft d=draft();PracticeEvaluationRequest r=new PracticeEvaluationRequest();r.notes.put("complaint","胸痛");Map<String,Object> context=service.context(d,r,d.scores,Collections.emptyList());
  String valid="{\"items\":[{\"id\":\"5\",\"score\":\"2.5\",\"reason\":\"已记录部位，未记录持续时间\",\"evidenceIds\":[\"E1\"]}]}";
  assertEquals("2.5",service.parse(valid,d.scores,context).get("total"));
  assertThrows(Exception.class,()->service.parse(valid.replace("2.5","6"),d.scores,context));
  assertThrows(Exception.class,()->service.parse(valid.replace("E1","E99"),d.scores,context));
  assertThrows(Exception.class,()->service.parse(valid.replace("[\"E1\"]","[]"),d.scores,context));
  assertThrows(Exception.class,()->service.parse("{\"items\":[]}",d.scores,context));
  assertThrows(Exception.class,()->service.parse(valid.replace("\"id\":\"5\"","\"id\":\"6\""),d.scores,context));
 }
 @Test void excludesOtherStageRulesWithoutCallingAI(){
  CaseDraft d=draft();d.scores.get(0).stage=2;CaseService cases=mock(CaseService.class);User actor=new User();when(cases.evaluationDetail(eq(actor),eq(1L),any())).thenReturn(d);
  PracticeEvaluationRequest r=new PracticeEvaluationRequest();r.sceneId="10";
  Map<String,Object> result=new PracticeEvaluationService(cases,null,null,json,null).evaluate(actor,1,r);
  assertTrue(((List<?>)result.get("items")).isEmpty());assertEquals("0",result.get("maxTotal"));
 }
 @Test void keepsActualOperationTimesAndLeavesLegacyRecordsUndated()throws Exception{
  CaseDraft d=draft();PracticeSubmission r=new PracticeSubmission();r.notes.put("complaint","胸痛");
  PracticeSubmission.Dialogue turn=new PracticeSubmission.Dialogue();turn.question="哪里痛";turn.answer="胸口";turn.occurredAt="2026-11-30T01:00:00Z";r.dialogues.add(turn);
  r.operationTimes.put("note:complaint","2026-11-30T01:01:00Z");
  com.fasterxml.jackson.databind.JsonNode rows=json.valueToTree(service.context(d,r,d.scores,Collections.emptyList())).path("evidence");
  assertEquals(turn.occurredAt,rows.get(0).path("time").asText());assertEquals("2026-11-30T01:01:00Z",rows.get(1).path("time").asText());
  r.operationTimes.clear();rows=json.valueToTree(service.context(d,r,d.scores,Collections.emptyList())).path("evidence");assertFalse(rows.get(1).has("time"));
  r.operationTimes.put("note:complaint","invalid");assertThrows(Exception.class,()->service.context(d,r,d.scores,Collections.emptyList()));
 }
}
