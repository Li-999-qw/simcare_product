package com.simcare.backend.modules.cases.controller;
import org.springframework.web.bind.annotation.*;
import javax.validation.Valid;
import javax.validation.constraints.*;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.application.SpeechRecognitionService;
import com.simcare.backend.platform.web.ApiResponse;
@RestController @RequestMapping("/api/v1/speech/recognize")
public class SpeechRecognitionController {
 private final SpeechRecognitionService service;
 public SpeechRecognitionController(SpeechRecognitionService service){this.service=service;}
 public static class Request {@NotBlank @Size(max=2400000) public String audio;}
 @PostMapping public ApiResponse<?> recognize(@RequestAttribute("currentUser") User u,@Valid @RequestBody Request r){return ApiResponse.ok(service.recognize(u,r.audio));}
}
