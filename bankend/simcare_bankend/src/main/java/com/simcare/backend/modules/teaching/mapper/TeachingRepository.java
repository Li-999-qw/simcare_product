package com.simcare.backend.modules.teaching.mapper;

import com.simcare.backend.platform.time.BeijingTime;
import com.simcare.backend.modules.teaching.dto.GroupRequest;
import com.simcare.backend.modules.teaching.vo.*;
import com.simcare.backend.platform.web.ApiException;
import java.security.SecureRandom;
import java.util.*;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;

@Repository
public class TeachingRepository {
    private final JdbcTemplate jdbc;
    private final SecureRandom random = new SecureRandom();
    public TeachingRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private static final RowMapper<GroupView> GROUP = (rs, row) -> {
        GroupView group = new GroupView();
        group.id = rs.getString("id");
        group.name = rs.getString("teaching_group_name");
        group.teacherName = rs.getString("teacher_name");
        group.note = rs.getString("note");
        group.iconKey = rs.getString("icon_key");
        group.iconImage = rs.getString("icon_image");
        group.createdAt = BeijingTime.toInstant(rs.getObject("create_time",java.time.LocalDateTime.class));
        group.studentCount = rs.getLong("student_count");
        return group;
    };
    private static final RowMapper<StudentView> STUDENT = (rs, row) -> {
        StudentView user = new StudentView();
        user.id = rs.getString("id");
        user.nickName = rs.getString("nick_name");
        user.username = rs.getString("username");
        user.studyId = rs.getString("study_id");
        user.major = rs.getString("major");
        user.joined = rs.getBoolean("joined");
        java.time.LocalDateTime joinedAt = rs.getObject("joined_at",java.time.LocalDateTime.class);
        user.joinedAt = BeijingTime.toInstant(joinedAt);
        return user;
    };
    private static final String GROUP_SELECT = "SELECT g.id, g.teaching_group_name, g.note, g.icon_key, g.icon_image, g.create_time, t.nick_name teacher_name, "
        + "(SELECT COUNT(*) FROM teaching_group_student m JOIN sys_user s ON s.id=m.student_id AND s.permission_id=100 AND s.is_delete=0 WHERE m.teaching_group_id=g.id AND m.is_delete=0) student_count "
        + "FROM teaching_group g JOIN sys_user t ON t.id=g.teaching_group_user_id ";
    private static final String STUDENT_SELECT = "SELECT u.id,u.nick_name,u.username,u.study_id,u.major, (m.id IS NOT NULL) joined, m.create_time joined_at ";

    public void requireOwned(long teacher, long groupId, boolean lock) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM teaching_group WHERE id=? AND teaching_group_user_id=? AND is_delete=0" + (lock ? " FOR UPDATE" : ""),
            Long.class, groupId, teacher);
        if (ids.isEmpty()) throw new ApiException(404, "GROUP_NOT_FOUND", "教学组不存在或无权访问");
    }

    public Map<String, Long> stats(long teacher) {
        Map<String, Long> result = new LinkedHashMap<>();
        result.put("groups", jdbc.queryForObject("SELECT COUNT(*) FROM teaching_group WHERE teaching_group_user_id=? AND is_delete=0", Long.class, teacher));
        result.put("students", jdbc.queryForObject("SELECT COUNT(DISTINCT m.student_id) FROM teaching_group g JOIN teaching_group_student m ON m.teaching_group_id=g.id AND m.is_delete=0 JOIN sys_user u ON u.id=m.student_id AND u.is_delete=0 AND u.permission_id=100 WHERE g.teaching_group_user_id=? AND g.is_delete=0", Long.class, teacher));
        return result;
    }

    public PageResult<GroupView> groups(long teacher, String keyword, int page, int size) {
        String where = "WHERE g.teaching_group_user_id=? AND g.is_delete=0 AND g.teaching_group_name LIKE ? ESCAPE '!' ";
        Object[] args = {teacher, like(keyword), size, (page - 1L) * size};
        List<GroupView> items = jdbc.query(GROUP_SELECT + where + "ORDER BY g.create_time DESC,g.id DESC LIMIT ? OFFSET ?", GROUP, args);
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM teaching_group g " + where, Long.class, teacher, like(keyword));
        return new PageResult<>(items, page, size, total);
    }

    public GroupView detail(long teacher, long groupId) {
        List<GroupView> items = jdbc.query(GROUP_SELECT + "WHERE g.id=? AND g.teaching_group_user_id=? AND g.is_delete=0", GROUP, groupId, teacher);
        if (items.isEmpty()) throw new ApiException(404, "GROUP_NOT_FOUND", "教学组不存在或无权访问");
        return items.get(0);
    }

    public long create(long teacher, GroupRequest request, String image) {
        long id = random.nextLong() & Long.MAX_VALUE;
        jdbc.update("INSERT INTO teaching_group(create_time,update_time,id,teaching_group_name,teaching_group_user_id,note,icon_key,icon_image) VALUES(?,?,?,?,?,?,?,?)", BeijingTime.now(), BeijingTime.now(),
            id, request.name.trim(), teacher, request.note, request.iconKey, image);
        return id;
    }

    public void update(long teacher, long groupId, GroupRequest request, String image) {
        jdbc.update("UPDATE teaching_group SET update_time=?,teaching_group_name=?,note=?,icon_key=?,icon_image=? WHERE id=? AND teaching_group_user_id=? AND is_delete=0",BeijingTime.now(),
            request.name.trim(), request.note, request.iconKey, image, groupId, teacher);
    }

    public void delete(long teacher, long groupId) {
        jdbc.update("UPDATE teaching_group_student SET update_time=?,is_delete=1 WHERE teaching_group_id=? AND is_delete=0",BeijingTime.now(), groupId);
        jdbc.update("UPDATE teaching_group SET update_time=?,is_delete=1 WHERE id=? AND teaching_group_user_id=?",BeijingTime.now(), groupId, teacher);
    }

    public PageResult<StudentView> students(long groupId, boolean membersOnly, String name, String studyId,
                                             String username, String major, int page, int size) {
        String from = "FROM sys_user u LEFT JOIN teaching_group_student m ON m.student_id=u.id AND m.teaching_group_id=? AND m.is_delete=0 "
            + "WHERE u.permission_id=100 AND u.is_delete=0 "
            + (membersOnly ? "AND m.id IS NOT NULL " : "")
            + "AND u.nick_name LIKE ? ESCAPE '!' AND COALESCE(u.study_id,'') LIKE ? ESCAPE '!' "
            + "AND u.username LIKE ? ESCAPE '!' AND COALESCE(u.major,'') LIKE ? ESCAPE '!' ";
        Object[] filters = {groupId, like(name), like(studyId), like(username), like(major)};
        List<Object> args = new ArrayList<>(Arrays.asList(filters));
        args.add(size);
        args.add((page - 1L) * size);
        List<StudentView> items = jdbc.query(STUDENT_SELECT + from + "ORDER BY u.nick_name,u.id LIMIT ? OFFSET ?", STUDENT, args.toArray());
        long total = jdbc.queryForObject("SELECT COUNT(*) " + from, Long.class, filters);
        return new PageResult<>(items, page, size, total);
    }

    public void requireStudent(long id) {
        List<Long> users = jdbc.queryForList("SELECT id FROM sys_user WHERE id=? AND permission_id=100 AND is_delete=0 FOR UPDATE", Long.class, id);
        if (users.isEmpty()) throw new ApiException(400, "INVALID_STUDENT", "所选账号已失效或不是学生，请刷新列表");
    }

    public void add(long groupId, long studentId) {
        List<Long> existing = jdbc.queryForList("SELECT id FROM teaching_group_student WHERE teaching_group_id=? AND student_id=?", Long.class, groupId, studentId);
        if (existing.isEmpty()) {
            jdbc.update("INSERT INTO teaching_group_student(create_time,update_time,id,teaching_group_id,student_id) VALUES(?,?,?,?,?)", BeijingTime.now(), BeijingTime.now(),
                random.nextLong() & Long.MAX_VALUE, groupId, studentId);
        } else {
            jdbc.update("UPDATE teaching_group_student SET update_time=?,is_delete=0,create_time=? WHERE id=? AND is_delete=1",BeijingTime.now(), BeijingTime.now(), existing.get(0));
        }
    }

    public void remove(long groupId, long studentId) {
        jdbc.update("UPDATE teaching_group_student SET update_time=?,is_delete=1 WHERE teaching_group_id=? AND student_id=? AND is_delete=0",BeijingTime.now(), groupId, studentId);
    }

    private String like(String value) {
        String input = value == null ? "" : value.trim();
        if (input.length() > 128) throw new ApiException(400, "INVALID_FILTER", "查询条件最多128个字符");
        return "%" + input.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }
}
