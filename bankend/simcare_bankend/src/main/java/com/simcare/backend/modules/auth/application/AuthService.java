package com.simcare.backend.modules.auth.application;
import com.simcare.backend.modules.auth.dto.*;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.auth.mapper.UserRepository;
import com.simcare.backend.modules.auth.vo.UserView;
import com.simcare.backend.platform.web.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.mindrot.jbcrypt.BCrypt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class AuthService {
    private final UserRepository users;
    private final CaptchaService captcha;
    private final TokenService tokens;
    private final String dummyHash = BCrypt.hashpw("dummy-password-for-timing", BCrypt.gensalt(12));
    public AuthService(UserRepository users, CaptchaService captcha, TokenService tokens) {
        this.users = users;
        this.captcha = captcha;
        this.tokens = tokens;
    }
    @Transactional
    public UserView register(RegisterRequest input) {
        if (!Integer.valueOf(100).equals(input.permissionId) && !Integer.valueOf(200).equals(input.permissionId)) {
            throw new ApiException(400, "INVALID_ROLE", "仅允许注册学生或教师");
        }
        if (input.password.length() < 8 || input.password.getBytes(StandardCharsets.UTF_8).length > 72
                || !input.password.equals(input.confirmPassword)) {
            throw new ApiException(400, "INVALID_PASSWORD", "密码至少8位、最多72字节，且两次输入一致");
        }
        if (users.reserved(input.username.trim())) {
            throw new ApiException(409, "RESERVED_USERNAME", "该用户名不可注册");
        }
        return new UserView(users.insert(input, BCrypt.hashpw(input.password, BCrypt.gensalt(12))));
    }
    public Map<String, Object> login(LoginRequest input) {
        captcha.verify(input.captchaId, input.captchaCode);
        User user = users.byUsername(input.username.trim());
        String hash = user == null ? dummyHash : user.passwordHash;
        boolean matches;
        try { matches = BCrypt.checkpw(input.password, hash); }
        catch (IllegalArgumentException error) { matches = false; }
        if (user == null || user.deleted || !matches || input.password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(401, "INVALID_CREDENTIALS", "用户名或密码错误");
        }
        if (!user.loginAllowed()) {
            boolean rejected = "REJECTED".equals(user.reviewStatus);
            throw new ApiException(403, rejected ? "REVIEW_REJECTED" : "REVIEW_PENDING",
                rejected ? "教师注册申请未通过审核" : "教师注册申请正在等待管理员审核");
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("token", tokens.issue(user.id, user.passwordHash));
        result.put("expiresIn", tokens.ttl);
        result.put("user", new UserView(user));
        return result;
    }
}
