package com.simcare.backend.modules.exams;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;import static org.junit.jupiter.api.Assertions.*;
import com.simcare.backend.modules.exams.mapper.StudentExamRepository;
import com.simcare.backend.modules.exams.application.StudentExamService;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.platform.web.ApiException;
class StudentResultsTest {
 @Test void onlyAuthenticatedStudentCanReadOwnResults(){
 StudentExamRepository repo=mock(StudentExamRepository.class);
 StudentExamService service=new StudentExamService(repo,null,null,null,null,null,null,null,null);
 User u=new User();u.id=42;u.permissionId=100;
 service.results(u);verify(repo).results(42);
 u.permissionId=200;assertThrows(ApiException.class,()->service.results(u));
 u.permissionId=100;u.deleted=true;assertThrows(ApiException.class,()->service.results(u));
 verifyNoMoreInteractions(repo);
 }
}
