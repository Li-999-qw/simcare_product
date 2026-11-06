package com.simcare.backend;
import com.simcare.backend.modules.auth.application.*;
import com.simcare.backend.modules.auth.dto.RegisterRequest;
import com.simcare.backend.modules.auth.mapper.UserRepository;
import com.simcare.backend.platform.web.ApiException;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class AuthServiceTest {
    private final UserRepository users = mock(UserRepository.class);
    private final CaptchaService captcha = mock(CaptchaService.class);
    private final TokenService tokens = mock(TokenService.class);
    private final AuthService service = new AuthService(users, captcha, tokens);
    private RegisterRequest input() {
        RegisterRequest input = new RegisterRequest();
        input.username = "student";
        input.nickName = "Student";
        input.password = "password123";
        input.confirmPassword = "password123";
        input.permissionId = 100;
        return input;
    }
    @Test void rejectsAdministratorRegistration() {
        RegisterRequest input = input();
        input.permissionId = 300;
        assertEquals("INVALID_ROLE", assertThrows(ApiException.class, () -> service.register(input)).code);
        verifyNoInteractions(users);
    }
    @Test void rejectsReservedUsername() {
        when(users.reserved("student")).thenReturn(true);
        assertEquals("RESERVED_USERNAME", assertThrows(ApiException.class, () -> service.register(input())).code);
        verify(users, never()).insert(any(), any());
    }
    @Test void rejectsPasswordMismatch() {
        RegisterRequest input = input();
        input.confirmPassword = "other-password";
        assertEquals("INVALID_PASSWORD", assertThrows(ApiException.class, () -> service.register(input)).code);
        verifyNoInteractions(users);
    }
    @Test void invalidCaptchaPreventsDatabaseAccess() {
        doThrow(new ApiException(400, "INVALID_CAPTCHA", "expired")).when(captcha).verify("id", "1234");
        com.simcare.backend.modules.auth.dto.LoginRequest input = new com.simcare.backend.modules.auth.dto.LoginRequest();
        input.captchaId = "id";
        input.captchaCode = "1234";
        assertThrows(ApiException.class, () -> service.login(input));
        verifyNoInteractions(users);
    }
    @Test void registrationSucceedsWithoutCaptcha() {
        RegisterRequest input = input();
        com.simcare.backend.modules.auth.entity.User user = new com.simcare.backend.modules.auth.entity.User();
        user.id = 42;
        user.permissionId = 100;
        when(users.insert(eq(input), anyString())).thenReturn(user);
        assertEquals("42", service.register(input).id);
        verifyNoInteractions(captcha);
        try (javax.validation.ValidatorFactory factory = javax.validation.Validation.buildDefaultValidatorFactory()) {
            assertTrue(factory.getValidator().validate(input).isEmpty());
        }
    }
}
