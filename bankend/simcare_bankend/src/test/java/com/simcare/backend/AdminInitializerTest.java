package com.simcare.backend;
import com.simcare.backend.modules.auth.application.AdminInitializer;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.auth.mapper.UserRepository;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class AdminInitializerTest {
    @Test void existingAdministratorIsNotOverwritten() {
        UserRepository users = mock(UserRepository.class);
        User user = new User();
        user.permissionId = 300;
        when(users.byUsername("admin")).thenReturn(user);
        new AdminInitializer(users, "initial").run(null);
        verify(users, never()).insert(any(), any());
    }
    @Test void existingStudentIsNotPromoted() {
        UserRepository users = mock(UserRepository.class);
        User user = new User();
        user.permissionId = 100;
        when(users.byUsername("admin")).thenReturn(user);
        assertThrows(IllegalStateException.class, () -> new AdminInitializer(users, "initial").run(null));
        verify(users, never()).insert(any(), any());
    }
}
