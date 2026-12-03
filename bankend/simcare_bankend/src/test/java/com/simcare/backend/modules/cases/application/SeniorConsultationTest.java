package com.simcare.backend.modules.cases.application;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.simcare.backend.modules.cases.dto.*;
import com.simcare.backend.platform.web.ApiException;
class SeniorConsultationTest {
 @Test void contextUsesCurrentStageAndOperationsWithoutRubric(){PracticeEvaluationService evaluation=mock(PracticeEvaluationService.class);Map<String,Object> ops=new LinkedHashMap<>();ops.put("rubric","hidden");ops.put("evidence",Arrays.asList("用户填写的诊断"));when(evaluation.context(any(),any(),anyList(),anyList())).thenReturn(ops);SeniorConsultationService service=new SeniorConsultationService(null,null,evaluation,null,new ObjectMapper());CaseDraft d=new CaseDraft();d.info.diagnosis="教学疾病";CaseDraft.Scene scene=new CaseDraft.Scene();scene.id="1";scene.status="当前病情";d.scenes.add(scene);CaseDraft.Scene future=new CaseDraft.Scene();future.status="未来秘密";d.scenes.add(future);SeniorConsultationService.Request r=new SeniorConsultationService.Request();r.snapshot=new PracticeEvaluationRequest();r.snapshot.sceneId="1";r.snapshot.caseVersion=d.version;Map<String,Object> context=service.context(r,d);String text=context.toString();assertTrue(text.contains("当前病情"));assertTrue(text.contains("用户填写的诊断"));assertFalse(text.contains("未来秘密"));assertFalse(text.contains("hidden"));r.snapshot.sceneId="2";assertThrows(ApiException.class,()->service.context(r,d));}
}
