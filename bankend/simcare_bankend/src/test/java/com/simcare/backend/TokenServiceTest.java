package com.simcare.backend;
import com.simcare.backend.modules.auth.application.TokenService;
import com.simcare.backend.platform.web.ApiException;
import java.util.Base64;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class TokenServiceTest {
    @Test void validatesIssuedTokenAndRejectsRevocation() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        TokenService tokens = new TokenService(redis, Base64.getEncoder().encodeToString(new byte[32]), "test", 60);
        String token = tokens.issue(42L);
        when(values.get(anyString())).thenReturn("42");
        assertEquals("42", tokens.verify("Bearer " + token).getSubject());
        when(values.get(anyString())).thenReturn(null);
        assertEquals(401, assertThrows(ApiException.class, () -> tokens.verify("Bearer " + token)).status);
        verify(values).set(anyString(), eq("42"), eq(Duration.ofSeconds(60)));
    }
    @Test void rejectsMalformedAuthorization() {
        TokenService tokens = new TokenService(mock(StringRedisTemplate.class),
            Base64.getEncoder().encodeToString(new byte[32]), "test", 60);
        for (String header : new String[]{null, "", "Bearer ", "Basic abc", "Bearer abc.def.xyz"}) {
            assertEquals(401, assertThrows(ApiException.class, () -> tokens.verify(header)).status);
        }
    }
}
