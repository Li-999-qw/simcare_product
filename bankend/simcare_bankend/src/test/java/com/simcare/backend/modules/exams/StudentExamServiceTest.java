package com.simcare.backend.modules.exams;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.application.*;
import com.simcare.backend.modules.cases.dto.*;
import com.simcare.backend.modules.cases.mapper.*;
import com.simcare.backend.modules.exams.application.StudentExamService;
import com.simcare.backend.modules.exams.mapper.StudentExamRepository;
import com.simcare.backend.platform.time.BeijingTime;
import com.simcare.backend.platform.web.ApiException;
import java.util.*;
import java.sql.Timestamp;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StudentExamServiceTest {
 StudentExamRepository repository=mock(StudentExamRepository.class);
 CaseRepository cases=mock(CaseRepository.class);
 PracticeService practice=mock(PracticeService.class);
 PatientConversationService chat=mock(PatientConversationService.class);
 PracticeFeedbackRepository feedback=mock(PracticeFeedbackRepository.class);
 ObjectMapper json=new ObjectMapper();
 StudentExamService service=new StudentExamService(repository,cases,practice,feedback,json,chat,mock(PatientSpeechService.class),mock(CaseMediaService.class),mock(MedicineRepository.class));
 User student=new User();Map<String,Object> attempt=new HashMap<>();CaseDraft draft=new CaseDraft();
 @BeforeEach void setup()throws Exception{
  student.id=10;student.permissionId=100;draft.info.diagnosis="secret diagnosis";draft.patient.pastHistory="hidden history";
  CaseDraft.Scene scene=new CaseDraft.Scene();scene.id="30";scene.name="接诊";scene.status="hidden condition";scene.teaching="hidden answer";ReportDraft report=new ReportDraft();report.title="血常规";report.conclusion="hidden report";scene.reports.add(report);draft.scenes.add(scene);draft.scores.add(new CaseDraft.Score());
  attempt.put("id",1L);attempt.put("case_id",20L);attempt.put("case_owner_id",2L);attempt.put("attempt_key","server-key");attempt.put("case_snapshot",json.writeValueAsString(draft));attempt.put("next_stage",0);attempt.put("status","IN_PROGRESS");attempt.put("deadline_at",Timestamp.valueOf(BeijingTime.now().plusHours(1)));
  when(repository.attempt(10,5,false)).thenReturn(attempt);when(repository.attempt(10,5,true)).thenReturn(attempt);
 }
 @Test void rejectsNonStudentsAndNonMembers(){student.permissionId=200;assertThrows(ApiException.class,()->service.list(student,"",1,10));student.permissionId=100;when(repository.exam(10,5,false)).thenThrow(new ApiException(404,"EXAM_NOT_FOUND","not member"));assertThrows(ApiException.class,()->service.detail(student,5,20));verifyNoInteractions(chat,practice);}
 @Test void hidesAnswersAndUsesServerOwnedAttempt()throws Exception{Map<String,Object> result=service.detail(student,5,20);CaseDraft visible=(CaseDraft)result.get("draft");assertTrue(visible.scores.isEmpty());assertEquals("",visible.patient.pastHistory);assertEquals("",visible.scenes.get(0).teaching);assertNull(visible.scenes.get(0).reports.get(0).conclusion);assertEquals("secret diagnosis",json.readValue(attempt.get("case_snapshot").toString(),CaseDraft.class).info.diagnosis);PatientConversationService.Conversation r=new PatientConversationService.Conversation();r.stageIndex=0;r.attemptKey="forged";service.conversation(student,5,20,r);assertEquals("server-key",r.attemptKey);verify(chat).reply(eq(student),eq(20L),eq(r),any(CaseDraft.class));}
 @Test void rejectsExpiredChatAndFutureStage(){PatientConversationService.Conversation r=new PatientConversationService.Conversation();r.stageIndex=1;assertThrows(ApiException.class,()->service.conversation(student,5,20,r));r.stageIndex=0;attempt.put("deadline_at",Timestamp.valueOf(BeijingTime.now().minusSeconds(1)));assertThrows(ApiException.class,()->service.conversation(student,5,20,r));verifyNoInteractions(chat);}
 @Test void submitsStudentOwnedAnswerAndLinksPractice(){PracticeSubmission r=new PracticeSubmission();r.attemptKey="forged";Map<String,Object> saved=new HashMap<>();saved.put("practiceId","900");saved.put("nextStage",1);when(practice.submitSnapshot(eq(student),eq(20L),eq(r),any(CaseDraft.class))).thenReturn(saved);service.submit(student,5,20,r);assertEquals("server-key",r.attemptKey);verify(repository).submitted(eq(1L),eq(900L),eq(true),any());}
 @Test void preventsRubricAccessBeforeFinishAndForeignPractice(){attempt.put("practice_id",900L);assertThrows(ApiException.class,()->service.feedback(student,5,20,900));attempt.put("status","COMPLETED");assertThrows(ApiException.class,()->service.feedback(student,5,20,901));service.feedback(student,5,20,900);verify(feedback).read(10,20,900);}
 @Test void replayDoesNotReopenCompletedExam(){attempt.put("practice_id",900L);attempt.put("status","COMPLETED");attempt.put("next_stage",4);PracticeSubmission r=new PracticeSubmission();r.stageIndex=0;Map<String,Object> saved=new HashMap<>();saved.put("practiceId","900");saved.put("nextStage",1);when(practice.submitSnapshot(eq(student),eq(20L),eq(r),any(CaseDraft.class))).thenReturn(saved);Map<String,Object> response=service.submit(student,5,20,r);assertEquals(4,response.get("nextStage"));assertEquals(true,response.get("completed"));verify(repository,never()).submitted(anyLong(),anyLong(),anyBoolean(),any());}
 @Test void startsOnceWithSnapshotAndRejectsExpiredNewExam(){Map<String,Object> exam=new HashMap<>();exam.put("case_id",20L);exam.put("create_user_id",2L);exam.put("duration_minutes",60);exam.put("end_date",java.sql.Date.valueOf(BeijingTime.now().toLocalDate().plusDays(1)));when(repository.exam(10,5,true)).thenReturn(exam);when(repository.attempt(10,5,true)).thenReturn(null,attempt);when(cases.detail(2,20)).thenReturn(draft);attempt.put("deadline_at",BeijingTime.now().plusHours(1));service.start(student,5);service.start(student,5);verify(repository,times(1)).start(eq(10L),eq(5L),eq(20L),eq(2L),contains("secret diagnosis"),anyString(),any(),any());exam.put("end_date",java.sql.Date.valueOf(BeijingTime.now().toLocalDate().minusDays(1)));when(repository.attempt(10,5,true)).thenReturn(null);assertThrows(ApiException.class,()->service.start(student,5));}
}
