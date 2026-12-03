package com.simcare.backend.modules.exams;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
import com.simcare.backend.modules.exams.application.ExamService;
import com.simcare.backend.modules.exams.mapper.ExamRepository;
import com.simcare.backend.modules.exams.dto.ExamRequest;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.platform.web.ApiException;
class ExamServiceTest {
 @Test void checksRoleOwnershipAndPagination(){ExamRepository r=mock(ExamRepository.class);ExamService s=new ExamService(r);User u=new User();u.id=12;u.permissionId=100;assertThrows(ApiException.class,()->s.list(u,"",1,10));u.permissionId=200;assertThrows(ApiException.class,()->s.list(u,"",0,10));ExamRequest q=new ExamRequest();q.groupId=1L;q.caseId=2L;assertThrows(ApiException.class,()->s.save(u,null,q));verify(r,never()).insert(anyLong(),any());when(r.ownedBinding(12,1,true)).thenReturn(true);when(r.ownedBinding(12,2,false)).thenReturn(true);s.save(u,null,q);verify(r).insert(12,q);when(r.lock(12,99)).thenReturn(null);assertThrows(ApiException.class,()->s.save(u,99L,q));assertThrows(ApiException.class,()->s.delete(u,99));}

 @Test void freezesBothBindingsAfterFirstAttemptButAllowsMetadataChanges(){
  ExamRepository r=mock(ExamRepository.class);ExamService s=new ExamService(r);
  User u=new User();u.id=12;u.permissionId=200;
  java.util.Map<String,Object> old=new java.util.HashMap<>();old.put("teaching_group_id",1L);old.put("case_id",2L);
  when(r.lock(12,99)).thenReturn(old);when(r.hasAttempts(99)).thenReturn(true);
  when(r.ownedBinding(anyLong(),anyLong(),anyBoolean())).thenReturn(true);when(r.update(eq(12L),eq(99L),any())).thenReturn(1);
  ExamRequest q=new ExamRequest();q.groupId=3L;q.caseId=2L;
  assertEquals("EXAM_BINDING_LOCKED",assertThrows(ApiException.class,()->s.save(u,99L,q)).code);
  q.groupId=1L;q.caseId=4L;
  assertEquals("EXAM_BINDING_LOCKED",assertThrows(ApiException.class,()->s.save(u,99L,q)).code);
  verify(r,never()).update(anyLong(),anyLong(),any());
  q.caseId=2L;s.save(u,99L,q);verify(r).update(12,99,q);
 }
 @Test void allowsRebindingBeforeAnyAttempt(){
  ExamRepository r=mock(ExamRepository.class);ExamService s=new ExamService(r);User u=new User();u.id=12;u.permissionId=200;
  java.util.Map<String,Object> old=new java.util.HashMap<>();old.put("teaching_group_id",1L);old.put("case_id",2L);
  when(r.lock(12,99)).thenReturn(old);when(r.ownedBinding(anyLong(),anyLong(),anyBoolean())).thenReturn(true);when(r.update(eq(12L),eq(99L),any())).thenReturn(1);
  ExamRequest q=new ExamRequest();q.groupId=3L;q.caseId=4L;s.save(u,99L,q);
  org.mockito.InOrder order=inOrder(r);order.verify(r).lock(12,99);order.verify(r).hasAttempts(99);order.verify(r).ownedBinding(12,3,true);order.verify(r).ownedBinding(12,4,false);order.verify(r).update(12,99,q);
 }
}
