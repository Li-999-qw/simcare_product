
package com.simcare.backend;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.teaching.application.*;
import com.simcare.backend.modules.teaching.mapper.TeachingRepository;
import com.simcare.backend.modules.teaching.dto.MemberRequest;
import com.simcare.backend.platform.web.ApiException;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class TeachingServiceTest {
    private final TeachingRepository repository=mock(TeachingRepository.class);
    private final TeachingService service=new TeachingService(repository,new GroupIconService());
    private User user(int role) { User u=new User();u.id=1;u.permissionId=role;return u; }
    private MemberRequest request(String... ids) { MemberRequest r=new MemberRequest();r.studentIds=Arrays.asList(ids);return r; }
    @Test void studentAndAdminCannotManageGroups() {
        for(int role:new int[]{100,300}) assertEquals("TEACHER_REQUIRED",assertThrows(ApiException.class,()->service.stats(user(role))).code);
        verifyNoInteractions(repository);
    }
    @Test void nonOwnerCannotChangeMembers() {
        doThrow(new ApiException(404,"GROUP_NOT_FOUND","missing")).when(repository).requireOwned(1,99,true);
        assertThrows(ApiException.class,()->service.changeMembers(user(200),99,request("2"),true));
        verify(repository,never()).add(anyLong(),anyLong());
    }
    @Test void invalidStudentStopsEntireBatchBeforeWrites() {
        doThrow(new ApiException(400,"INVALID_STUDENT","invalid")).when(repository).requireStudent(3);
        assertThrows(ApiException.class,()->service.changeMembers(user(200),99,request("2","3"),true));
        verify(repository,never()).add(anyLong(),anyLong());
    }
    @Test void deduplicatesBatchAndValidatesBeforeAdding() {
        service.changeMembers(user(200),99,request("3","2","3"),true);
        org.mockito.InOrder order=inOrder(repository);
        order.verify(repository).requireOwned(1,99,true);
        order.verify(repository).requireStudent(2);order.verify(repository).requireStudent(3);
        order.verify(repository).add(99,2);order.verify(repository).add(99,3);
        verifyNoMoreInteractions(repository);
    }
    @Test void rejectsInvalidPagination() {
        assertThrows(ApiException.class,()->service.groups(user(200),"",0,5));
        assertThrows(ApiException.class,()->service.groups(user(200),"",1,101));
        verifyNoInteractions(repository);
    }
}
