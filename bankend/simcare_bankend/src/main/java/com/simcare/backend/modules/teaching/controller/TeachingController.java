package com.simcare.backend.modules.teaching.controller;

import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.teaching.application.TeachingService;
import com.simcare.backend.modules.teaching.dto.*;
import com.simcare.backend.platform.web.ApiResponse;
import javax.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/teaching-groups")
public class TeachingController {
    private final TeachingService service;
    public TeachingController(TeachingService service) { this.service = service; }
    @GetMapping("/stats")
    public ApiResponse<?> stats(@RequestAttribute("currentUser") User actor) {
        return ApiResponse.ok(service.stats(actor));
    }
    @GetMapping
    public ApiResponse<?> list(@RequestAttribute("currentUser") User actor,
        @RequestParam(defaultValue="") String keyword, @RequestParam(defaultValue="1") int page,
        @RequestParam(defaultValue="20") int size) {
        return ApiResponse.ok(service.groups(actor, keyword, page, size));
    }
    @GetMapping("/{id}")
    public ApiResponse<?> detail(@RequestAttribute("currentUser") User actor, @PathVariable long id) {
        return ApiResponse.ok(service.detail(actor, id));
    }
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<?> create(@RequestAttribute("currentUser") User actor, @Valid @RequestBody GroupRequest request) {
        return ApiResponse.ok(service.create(actor, request));
    }
    @PutMapping("/{id}")
    public ApiResponse<?> update(@RequestAttribute("currentUser") User actor, @PathVariable long id,
                                 @Valid @RequestBody GroupRequest request) {
        return ApiResponse.ok(service.update(actor, id, request));
    }
    @DeleteMapping("/{id}")
    public ApiResponse<?> delete(@RequestAttribute("currentUser") User actor, @PathVariable long id) {
        service.delete(actor, id);
        return ApiResponse.ok(null);
    }
    @GetMapping("/{id}/students")
    public ApiResponse<?> students(@RequestAttribute("currentUser") User actor, @PathVariable long id,
        @RequestParam(defaultValue="false") boolean membersOnly,
        @RequestParam(defaultValue="") String name, @RequestParam(defaultValue="") String studyId,
        @RequestParam(defaultValue="") String username, @RequestParam(defaultValue="") String major,
        @RequestParam(defaultValue="1") int page, @RequestParam(defaultValue="20") int size) {
        return ApiResponse.ok(service.students(actor, id, membersOnly, name, studyId, username, major, page, size));
    }
    @PostMapping("/{id}/members")
    public ApiResponse<?> add(@RequestAttribute("currentUser") User actor, @PathVariable long id,
                              @Valid @RequestBody MemberRequest request) {
        service.changeMembers(actor, id, request, true);
        return ApiResponse.ok(null);
    }
    @PostMapping("/{id}/members/remove")
    public ApiResponse<?> remove(@RequestAttribute("currentUser") User actor, @PathVariable long id,
                                 @Valid @RequestBody MemberRequest request) {
        service.changeMembers(actor, id, request, false);
        return ApiResponse.ok(null);
    }
}
