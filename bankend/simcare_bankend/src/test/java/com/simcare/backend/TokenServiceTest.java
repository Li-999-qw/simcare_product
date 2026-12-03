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
    @Test void passwordResetInvalidatesAllOldSessionsAtInterceptor() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked") ValueOperations<String, String> values = mock(ValueOperations.class);
        java.util.Map<String, String> store = new java.util.HashMap<>();
        when(redis.opsForValue()).thenReturn(values);
        doAnswer(call -> { store.put(call.getArgument(0), call.getArgument(1)); return null; })
            .when(values).set(anyString(), anyString(), any(Duration.class));
        when(values.get(anyString())).thenAnswer(call -> store.get(call.getArgument(0)));
        TokenService tokens = new TokenService(redis, Base64.getEncoder().encodeToString(new byte[32]), "test", 60);
        com.simcare.backend.modules.auth.entity.User user = new com.simcare.backend.modules.auth.entity.User();
        user.id = 42; user.permissionId = 100; user.passwordHash = "old-hash";
        com.simcare.backend.modules.auth.mapper.UserRepository users = mock(com.simcare.backend.modules.auth.mapper.UserRepository.class);
        when(users.byId(42)).thenReturn(user);
        com.simcare.backend.platform.config.LoginInterceptor interceptor = new com.simcare.backend.platform.config.LoginInterceptor(tokens, users);
        String first = tokens.issue(42, user.passwordHash), second = tokens.issue(42, user.passwordHash);
        org.springframework.mock.web.MockHttpServletRequest request = new org.springframework.mock.web.MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + first);
        assertTrue(interceptor.preHandle(request, null, null));
        user.passwordHash = "reset-hash";
        for (String token : new String[]{first, second, tokens.issue(42, "old-hash")}) {
            request.removeHeader("Authorization"); request.addHeader("Authorization", "Bearer " + token);
            assertEquals(401, assertThrows(ApiException.class, () -> interceptor.preHandle(request, null, null)).status);
        }
        request.removeHeader("Authorization"); request.addHeader("Authorization", "Bearer " + tokens.issue(42, user.passwordHash));
        assertTrue(interceptor.preHandle(request, null, null));
        store.keySet().removeIf(key -> key.contains(":session-credential:"));
        assertEquals(401, assertThrows(ApiException.class, () -> interceptor.preHandle(request, null, null)).status);
    }
    @Test void validatesIssuedTokenAndRejectsRevocation() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        TokenService tokens = new TokenService(redis, Base64.getEncoder().encodeToString(new byte[32]), "test", 60);
        String token = tokens.issue(42L, "old-hash");
        when(values.get(anyString())).thenReturn("42");
        assertEquals("42", tokens.verify("Bearer " + token).getSubject());
        when(values.get(anyString())).thenReturn(null);
        assertEquals(401, assertThrows(ApiException.class, () -> tokens.verify("Bearer " + token)).status);
        verify(values).set(anyString(), eq("42"), eq(Duration.ofSeconds(60)));
    }
    @Test void permanentSessionIsReplacedOnLoginAndRevocable() {
        StringRedisTemplate redis=mock(StringRedisTemplate.class);
        ValueOperations<String,String> values=mock(ValueOperations.class);
        java.util.Map<String,String> store=new java.util.HashMap<>();
        when(redis.opsForValue()).thenReturn(values);
        doAnswer(c->{store.put(c.getArgument(0),c.getArgument(1));return null;}).when(values).set(anyString(),anyString());
        when(values.getAndSet(anyString(),anyString())).thenAnswer(c->store.put(c.getArgument(0),c.getArgument(1)));
        when(values.get(anyString())).thenAnswer(c->store.get(c.getArgument(0)));
        when(redis.delete(anyCollection())).thenAnswer(c->{java.util.Collection<String> keys=c.getArgument(0);keys.forEach(store::remove);return (long)keys.size();});
        TokenService tokens=new TokenService(redis,Base64.getEncoder().encodeToString(new byte[32]),"test",0);
        String first=tokens.issue(42,"hash");
        assertNull(tokens.verify("Bearer "+first).getExpiration());
        tokens.verifyCredential(tokens.verify("Bearer "+first),"hash");
        String second=tokens.issue(42,"hash");
        assertThrows(ApiException.class,()->tokens.verify("Bearer "+first));
        assertThrows(ApiException.class,()->tokens.verifyCredential(tokens.verify("Bearer "+second),"changed"));
        tokens.revoke(tokens.verify("Bearer "+second));
        assertThrows(ApiException.class,()->tokens.verify("Bearer "+second));
        verify(values,never()).set(anyString(),anyString(),any(Duration.class));
    }
    @Test void rejectsMalformedAuthorization() {
        TokenService tokens = new TokenService(mock(StringRedisTemplate.class),
            Base64.getEncoder().encodeToString(new byte[32]), "test", 60);
        for (String header : new String[]{null, "", "Bearer ", "Basic abc", "Bearer abc.def.xyz"}) {
            assertEquals(401, assertThrows(ApiException.class, () -> tokens.verify(header)).status);
        }
    }
}
