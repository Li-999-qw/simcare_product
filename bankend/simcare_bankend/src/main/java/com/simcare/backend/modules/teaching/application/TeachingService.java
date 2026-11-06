package com.simcare.backend.modules.teaching.application;

import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.teaching.dto.*;
import com.simcare.backend.modules.teaching.mapper.TeachingRepository;
import com.simcare.backend.modules.teaching.vo.*;
import com.simcare.backend.platform.web.ApiException;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeachingService {
    private final TeachingRepository repository;
    private final GroupIconService icons;
    public TeachingService(TeachingRepository repository, GroupIconService icons) {
        this.repository = repository; this.icons = icons;
    }
    public void requireTeacher(User actor) {
        if (actor.permissionId != 200 || actor.deleted) throw new ApiException(403, "TEACHER_REQUIRED", "仅教师账号可使用教学组管理");
    }
    private void page(int page, int size) {
        if (page < 1 || size < 1 || size > 100) throw new ApiException(400, "INVALID_PAGE", "页码从1开始，每页最多100条");
    }
    public Map<String, Long> stats(User actor) {
        requireTeacher(actor);
        return repository.stats(actor.id);
    }
    public PageResult<GroupView> groups(User actor, String keyword, int page, int size) {
        requireTeacher(actor); page(page, size);
        return repository.groups(actor.id, keyword, page, size);
    }
    public GroupView detail(User actor, long id) {
        requireTeacher(actor);
        return repository.detail(actor.id, id);
    }
    @Transactional
    public GroupView create(User actor, GroupRequest request) {
        requireTeacher(actor);
        icons.validateKey(request.iconKey);
        String image = icons.normalize(request.iconImage);
        long id = repository.create(actor.id, request, image);
        return repository.detail(actor.id, id);
    }
    @Transactional
    public GroupView update(User actor, long id, GroupRequest request) {
        requireTeacher(actor);
        icons.validateKey(request.iconKey);
        String image = icons.normalize(request.iconImage);
        repository.requireOwned(actor.id, id, true);
        repository.update(actor.id, id, request, image);
        return repository.detail(actor.id, id);
    }
    @Transactional
    public void delete(User actor, long id) {
        requireTeacher(actor);
        repository.requireOwned(actor.id, id, true);
        repository.delete(actor.id, id);
    }
    public PageResult<StudentView> students(User actor, long id, boolean membersOnly, String name,
                                           String studyId, String username, String major, int page, int size) {
        requireTeacher(actor); page(page, size);
        repository.requireOwned(actor.id, id, false);
        return repository.students(id, membersOnly, name, studyId, username, major, page, size);
    }
    @Transactional
    public void changeMembers(User actor, long id, MemberRequest request, boolean add) {
        requireTeacher(actor);
        repository.requireOwned(actor.id, id, true);
        SortedSet<Long> ids = new TreeSet<>();
        try {
            for (String value : request.studentIds) ids.add(Long.parseLong(value));
        } catch (NumberFormatException error) {
            throw new ApiException(400, "INVALID_STUDENT_ID", "学生编号格式错误");
        }
        if (add) for (long student : ids) repository.requireStudent(student);
        for (long student : ids) {
            if (add) repository.add(id, student);
            else repository.remove(id, student);
        }
    }
}
