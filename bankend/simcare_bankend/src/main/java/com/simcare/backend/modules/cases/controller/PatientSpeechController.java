package com.simcare.backend.modules.cases.controller;

import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.application.PatientSpeechService;
import com.simcare.backend.platform.web.ApiResponse;
import javax.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/cases/{id}/practice")
public class PatientSpeechController {
    private final PatientSpeechService service;
    public PatientSpeechController(PatientSpeechService service) { this.service=service; }
    @PostMapping("/speech")
    public ApiResponse<?> speech(@RequestAttribute("currentUser") User actor, @PathVariable long id,
                                  @Valid @RequestBody PatientSpeechService.SpeechRequest request) {
        return ApiResponse.ok(service.speak(actor,id,request));
    }
}
