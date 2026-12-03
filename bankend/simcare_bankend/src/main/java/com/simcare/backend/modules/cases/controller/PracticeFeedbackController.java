package com.simcare.backend.modules.cases.controller;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.mapper.PracticeFeedbackRepository;
import com.simcare.backend.platform.web.ApiResponse;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/cases/{id}/practice")
public class PracticeFeedbackController {
    private final PracticeFeedbackRepository repository;
    public PracticeFeedbackController(PracticeFeedbackRepository repository) { this.repository=repository; }
    @GetMapping("/{practiceId}/feedback")
    public ApiResponse<?> read(@RequestAttribute("currentUser") User actor,@PathVariable long id,@PathVariable long practiceId) {
        if(actor.permissionId!=200||actor.deleted)throw new com.simcare.backend.platform.web.ApiException(403,"TEACHER_REQUIRED","请从考试入口查看考试结果");
        return ApiResponse.ok(repository.read(actor.id,id,practiceId));
    }
}
