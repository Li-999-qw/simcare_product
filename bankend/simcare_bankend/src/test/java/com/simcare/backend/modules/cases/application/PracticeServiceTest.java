package com.simcare.backend.modules.cases.application;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.dto.*;
import com.simcare.backend.modules.cases.mapper.*;
import com.simcare.backend.platform.web.ApiException;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class PracticeServiceTest {
 @Test void laterStagesCannotWriteFirstStageTables(){
  CaseService cases=mock(CaseService.class);CaseRepository cr=mock(CaseRepository.class);PracticeRepository repo=mock(PracticeRepository.class);
  PracticeService service=new PracticeService(cases,cr,repo,new ObjectMapper(),null);
  for(int stage:Arrays.asList(4,5)){
   PracticeSubmission request=new PracticeSubmission();request.stageIndex=stage;
   ApiException error=assertThrows(ApiException.class,()->service.submit(new User(),2L,request));
   assertEquals("STAGE_STORAGE_UNAVAILABLE",error.code);
  }
  verifyNoInteractions(cases,cr,repo);
 }
 @Test void savesAllModulesAndKeepsRepeatedExamBatches(){
  CaseService cases=mock(CaseService.class);CaseRepository cr=mock(CaseRepository.class);PracticeRepository repo=mock(PracticeRepository.class);
  CaseDraft d=new CaseDraft();CaseDraft.Scene scene=new CaseDraft.Scene();scene.id="7";scene.name="接诊";d.scenes.add(scene);
  User user=new User();user.id=1L;when(cases.detail(user,2L)).thenReturn(d);
  Map<String,Object> state=new HashMap<>();state.put("id",3L);state.put("case_version",0);state.put("next_stage",0);
  when(repo.lock(eq(1L),eq(2L),anyString(),eq(0),eq(1),any())).thenReturn(state);
  Map<String,Object> item=new HashMap<>();item.put("id","9");item.put("name","体温");item.put("defaultValue","36.5");when(cr.bodyItems()).thenReturn(Arrays.asList(item));
  PracticeSubmission r=new PracticeSubmission();r.attemptKey=UUID.randomUUID().toString();r.sceneId="7";r.notes.put("complaint","胸痛");
  PracticeSubmission.Exam exam=new PracticeSubmission.Exam();exam.performedAt="2026-11-24T01:00:00Z";exam.itemIds.add("9");r.examinations.add(exam);r.examinations.add(exam);
  PracticeService service=new PracticeService(cases,cr,repo,new ObjectMapper(),new PracticeEvaluationService(null,null,null,new ObjectMapper(),null));
  assertEquals(true,service.submit(user,2L,r).get("completed"));
  verify(repo,times(5)).insert(anyString(),eq(3L),eq(7L),eq(0),eq("接诊"),anyMap(),any());
  verify(repo).insert(eq("examination"),eq(3L),eq(7L),eq(0),eq("接诊"),argThat(m->m.get("batches").toString().contains("\"sequence\":2")&&m.get("batches").toString().contains("36.5")),any());
  verify(repo).advance(eq(3L),eq(1),any());
  state.put("next_stage",1);when(repo.hash(3L,0)).thenReturn("different");
  assertThrows(ApiException.class,()->service.submit(user,2L,r));
  r.stageIndex=1;assertThrows(ApiException.class,()->service.submit(user,2L,r));
 }
}
