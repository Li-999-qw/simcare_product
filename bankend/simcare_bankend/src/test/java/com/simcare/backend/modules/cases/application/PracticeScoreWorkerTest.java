package com.simcare.backend.modules.cases.application;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.simcare.backend.modules.cases.mapper.PracticeScoreRepository;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
class PracticeScoreWorkerTest {
 private Map<String,Object> job(){Map<String,Object> job=new HashMap<>();job.put("id",1L);job.put("user_id",2L);job.put("case_id",3L);job.put("case_version",4);job.put("stage_index",0);job.put("snapshot_json","{\"rubric\":[],\"context\":{\"stage\":\"接诊\"}}");return job;}
 @Test void scoresStoredSnapshotAndCommitsResults()throws Exception{
  PracticeScoreRepository repository=mock(PracticeScoreRepository.class);PracticeEvaluationService evaluation=mock(PracticeEvaluationService.class);
  Map<String,Object> job=job(),result=Collections.singletonMap("items",Collections.emptyList());
  when(evaluation.evaluateSnapshot(any(),eq(3L),eq(4),eq(0),anyList(),eq(Collections.singletonMap("stage","接诊")))).thenReturn(result);
  new PracticeScoreWorker(repository,evaluation,new ObjectMapper()).process(job);
  verify(repository).complete(job,result);verify(repository,never()).fail(anyMap(),anyString());
 }
 @Test void providerFailureQueuesRetryWithoutSavingFakeScores()throws Exception{
  PracticeScoreRepository repository=mock(PracticeScoreRepository.class);PracticeEvaluationService evaluation=mock(PracticeEvaluationService.class);Map<String,Object> job=job();
  when(evaluation.evaluateSnapshot(any(),anyLong(),anyInt(),anyInt(),anyList(),anyMap())).thenThrow(new RuntimeException());
  new PracticeScoreWorker(repository,evaluation,new ObjectMapper()).process(job);
  verify(repository).fail(job,"SCORING_ERROR");verify(repository,never()).complete(anyMap(),anyMap());
 }
}
