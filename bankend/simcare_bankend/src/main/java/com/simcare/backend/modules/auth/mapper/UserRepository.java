package com.simcare.backend.modules.auth.mapper;
import com.simcare.backend.platform.time.BeijingTime;
import java.security.SecureRandom;
import java.util.List;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.auth.dto.RegisterRequest;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;
@Repository
public class UserRepository {
    private final JdbcTemplate jdbc;
    private final SecureRandom random = new SecureRandom();
    private static final String COLUMNS = "id, username, password, nick_name, permission_id, is_delete, review_status";
    private static final RowMapper<User> MAPPER = (rs, row) -> {
        User user = new User();
        user.id = rs.getLong("id");
        user.username = rs.getString("username");
        user.passwordHash = rs.getString("password");
        user.nickName = rs.getString("nick_name");
        user.permissionId = rs.getInt("permission_id");
        user.deleted = rs.getInt("is_delete") != 0;
        user.reviewStatus = rs.getString("review_status");
        return user;
    };
    public UserRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public User byUsername(String username) {
        return first(jdbc.query("SELECT " + COLUMNS + " FROM sys_user WHERE username = ?", MAPPER, username));
    }
    public User byId(long id) {
        return first(jdbc.query("SELECT " + COLUMNS + " FROM sys_user WHERE id = ?", MAPPER, id));
    }
    private User first(List<User> users) { return users.isEmpty() ? null : users.get(0); }
    public boolean reserved(String username) {
        // Match the actual username collation, including case/accent equivalence.
        return Boolean.TRUE.equals(jdbc.queryForObject(
            "SELECT CONVERT(? USING utf8mb4) COLLATE utf8mb4_0900_ai_ci = 'admin'", Boolean.class, username));
    }
    public User insert(RegisterRequest input, String hash) {
        // Existing schema has externally assigned BIGINT IDs; retain that contract.
        long id = random.nextLong() & Long.MAX_VALUE;
        jdbc.update("INSERT INTO sys_user (create_time,update_time,id, permission_id, username, password, nick_name, study_id, gender, phone, major, note, review_status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", BeijingTime.now(), BeijingTime.now(),
            id, input.permissionId, input.username.trim(), hash, input.nickName.trim(),
            optional(input.studyId), optional(input.gender), optional(input.phone), optional(input.major), optional(input.note), input.permissionId == 200 ? "PENDING" : "EXEMPT");
        return byId(id);
    }
    private String optional(String value) { return value == null || value.trim().isEmpty() ? null : value.trim(); }
}
