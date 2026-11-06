package com.simcare.backend.modules.auth.application;
import com.simcare.backend.modules.auth.dto.RegisterRequest;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.auth.mapper.UserRepository;
import java.nio.charset.StandardCharsets;
import org.mindrot.jbcrypt.BCrypt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
@Component
@ConditionalOnProperty(name="simcare.initialize-admin", havingValue="true")
public class AdminInitializer implements ApplicationRunner {
    private final UserRepository users;
    private final String password;
    public AdminInitializer(UserRepository users, @Value("${SIMCARE_INITIAL_ADMIN_PASSWORD}") String password) {
        this.users = users; this.password = password;
    }
    @Override
    public void run(ApplicationArguments args) {
        User existing = users.byUsername("admin");
        if (existing != null) { check(existing); return; }
        if (password.length() < 7 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("Invalid initial admin password length");
        }
        RegisterRequest input = new RegisterRequest();
        input.username = "admin";
        input.nickName = "系统管理员";
        input.permissionId = 300;
        try { users.insert(input, BCrypt.hashpw(password, BCrypt.gensalt(12))); }
        catch (DuplicateKeyException error) { check(users.byUsername("admin")); }
    }
    private void check(User user) {
        if (user == null || user.deleted || user.permissionId != 300) {
            throw new IllegalStateException("Existing admin identity conflicts with initialization");
        }
    }
}

