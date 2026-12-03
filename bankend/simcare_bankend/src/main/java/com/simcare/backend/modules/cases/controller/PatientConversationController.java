package com.simcare.backend.modules.cases.controller;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.application.PatientConversationService;
import com.simcare.backend.platform.web.ApiResponse;
import javax.validation.Valid;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/v1/cases/{id}/practice")
public class PatientConversationController {
    private final PatientConversationService service;
    public PatientConversationController(PatientConversationService service){this.service=service;}
    @PostMapping("/conversation")
    public ApiResponse<?> reply(@RequestAttribute("currentUser") User actor,@PathVariable long id,@Valid @RequestBody PatientConversationService.Conversation request){return ApiResponse.ok(service.reply(actor,id,request));}
}
