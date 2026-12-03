package com.simcare.backend.modules.cases;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.simcare.backend.modules.cases.mapper.CaseRepository;
import com.simcare.backend.platform.web.ApiException;
class CaseDeletionGuardTest {
 @Test void rejectsActiveExamAndHistoricalAttemptReferences(){
  for(String reference:Arrays.asList("exam_info","exam_attempt")){
   JdbcTemplate db=mock(JdbcTemplate.class);CaseRepository repository=new CaseRepository(db,new ObjectMapper());
   when(db.queryForList("SELECT patient_info_id patientId,version,is_public published FROM case_desing_info WHERE id=? AND create_user_id=? AND is_delete=0 FOR UPDATE",2L,12L)).thenReturn(Collections.singletonList(new HashMap<>()));
   when(db.queryForList("SELECT id FROM "+reference+" WHERE case_id=? AND is_delete=0 LIMIT 1 FOR UPDATE",2L)).thenReturn(Collections.singletonList(Collections.singletonMap("id",99L)));
   assertEquals("CASE_REFERENCED_BY_EXAM",assertThrows(ApiException.class,()->repository.delete(12,2)).code);
   assertTrue(mockingDetails(db).getInvocations().stream().noneMatch(i->i.getMethod().getName().equals("update")));
  }
 }
 @Test void deletesUnreferencedCase(){
  JdbcTemplate db=mock(JdbcTemplate.class);CaseRepository repository=new CaseRepository(db,new ObjectMapper());
  when(db.queryForList("SELECT patient_info_id patientId,version,is_public published FROM case_desing_info WHERE id=? AND create_user_id=? AND is_delete=0 FOR UPDATE",2L,12L)).thenReturn(Collections.singletonList(new HashMap<>()));
  repository.delete(12,2);
  assertTrue(mockingDetails(db).getInvocations().stream().anyMatch(i->i.getMethod().getName().equals("update")&&i.getArgument(0).toString().startsWith("UPDATE case_desing_info SET")));
 }
}
