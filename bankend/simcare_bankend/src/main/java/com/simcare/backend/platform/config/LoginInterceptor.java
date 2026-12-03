package com.simcare.backend.platform.config;
import com.simcare.backend.modules.auth.application.TokenService;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.auth.mapper.UserRepository;
import io.jsonwebtoken.Claims;
import javax.servlet.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
@Component
public class LoginInterceptor implements HandlerInterceptor {
    private final TokenService tokens;
    private final UserRepository users;
    public LoginInterceptor(TokenService tokens, UserRepository users) { this.tokens = tokens; this.users = users; }
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Claims claims = tokens.verify(request.getHeader("Authorization"));
        User user = users.byId(Long.parseLong(claims.getSubject()));
        if (user == null || user.deleted || !user.loginAllowed()) throw TokenService.denied();
        tokens.verifyCredential(claims, user.passwordHash);
        request.setAttribute("currentUser", user);
        request.setAttribute("currentClaims", claims);
        return true;
    }
}
