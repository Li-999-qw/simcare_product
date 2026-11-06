package com.simcare.backend.modules.auth.controller;
import com.simcare.backend.modules.auth.application.*;
import com.simcare.backend.modules.auth.dto.*;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.auth.vo.UserView;
import com.simcare.backend.platform.web.ApiResponse;
import io.jsonwebtoken.Claims;
import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService auth;
    private final CaptchaService captcha;
    private final TokenService tokens;
    public AuthController(AuthService auth, CaptchaService captcha, TokenService tokens) {
        this.auth = auth; this.captcha = captcha; this.tokens = tokens;
    }
    @GetMapping("/captcha")
    public ApiResponse<?> captcha(HttpServletRequest request) {
        captcha.limit("captcha", request.getRemoteAddr());
        return ApiResponse.ok(captcha.create());
    }
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<?> register(@Valid @RequestBody RegisterRequest input, HttpServletRequest request) {
        captcha.limit("register", request.getRemoteAddr());
        return ApiResponse.ok(auth.register(input));
    }
    @PostMapping("/login")
    public ApiResponse<?> login(@Valid @RequestBody LoginRequest input, HttpServletRequest request) {
        captcha.limit("login", request.getRemoteAddr());
        return ApiResponse.ok(auth.login(input));
    }
    @GetMapping("/me")
    public ApiResponse<?> me(@RequestAttribute("currentUser") User user) {
        return ApiResponse.ok(new UserView(user));
    }
    @PostMapping("/logout")
    public ApiResponse<?> logout(@RequestAttribute("currentClaims") Claims claims) {
        tokens.revoke(claims);
        return ApiResponse.ok(null);
    }
}
