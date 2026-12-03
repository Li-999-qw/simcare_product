package com.simcare.backend.modules.practices.controller;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.practices.application.StudentPracticeService;
import com.simcare.backend.modules.cases.application.*;
import com.simcare.backend.modules.cases.dto.PracticeSubmission;
import com.simcare.backend.platform.web.ApiResponse;
import javax.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/student/practices")
public class StudentPracticeController {
 private final StudentPracticeService service;
 public StudentPracticeController(StudentPracticeService service){this.service=service;}
 @PostMapping("/{sessionId}/cases/{id}/practice/senior-consultation") public ApiResponse<?> consult(@RequestAttribute("currentUser") User u,@PathVariable long sessionId,@PathVariable long id,@Valid @RequestBody SeniorConsultationService.Request r){return ApiResponse.ok(service.consult(u,sessionId,id,r));}
 @GetMapping public ApiResponse<?> list(@RequestAttribute("currentUser") User u,@RequestParam(defaultValue="") String keyword,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="9") int size){return ApiResponse.ok(service.list(u,keyword,page,size));}
 @PostMapping("/cases/{sessionId}/start") public ApiResponse<?> start(@RequestAttribute("currentUser") User u,@PathVariable long sessionId){return ApiResponse.ok(service.start(u,sessionId));}
 @GetMapping("/cases/{id}/cover") public ApiResponse<?> cover(@RequestAttribute("currentUser") User u,@PathVariable long id){return ApiResponse.ok(service.cover(u,id));}
 @PostMapping("/{sessionId}/cases/{id}/practice/evaluation") public ApiResponse<?> evaluate(@RequestAttribute("currentUser") User u,@PathVariable long sessionId,@PathVariable long id,@Valid @RequestBody com.simcare.backend.modules.cases.dto.PracticeEvaluationRequest r){return ApiResponse.ok(service.evaluate(u,sessionId,id,r));}
 @GetMapping("/{sessionId}/cases/{id}") public ApiResponse<?> detail(@RequestAttribute("currentUser") User u,@PathVariable long sessionId,@PathVariable long id){return ApiResponse.ok(service.detail(u,sessionId,id));}
 @GetMapping("/{sessionId}/cases/metadata") public ApiResponse<?> metadata(@RequestAttribute("currentUser") User u,@PathVariable long sessionId){return ApiResponse.ok(service.metadata(u,sessionId));}
 @GetMapping("/{sessionId}/cases/medicines") public ApiResponse<?> medicines(@RequestAttribute("currentUser") User u,@PathVariable long sessionId,@RequestParam(defaultValue="") String keyword){return ApiResponse.ok(service.medicine(u,sessionId,keyword));}
 @GetMapping("/{sessionId}/cases/media/{key}") public ApiResponse<?> image(@RequestAttribute("currentUser") User u,@PathVariable long sessionId,@PathVariable String key){return ApiResponse.ok(service.file(u,sessionId,key,false));}
 @GetMapping("/{sessionId}/cases/report-media/{key}") public ApiResponse<?> file(@RequestAttribute("currentUser") User u,@PathVariable long sessionId,@PathVariable String key){return ApiResponse.ok(service.file(u,sessionId,key,true));}
 @PostMapping("/{sessionId}/cases/{id}/practice/conversation") public ApiResponse<?> conversation(@RequestAttribute("currentUser") User u,@PathVariable long sessionId,@PathVariable long id,@Valid @RequestBody PatientConversationService.Conversation r){return ApiResponse.ok(service.conversation(u,sessionId,id,r));}
 @PostMapping("/{sessionId}/cases/{id}/practice/speech") public ApiResponse<?> speech(@RequestAttribute("currentUser") User u,@PathVariable long sessionId,@PathVariable long id,@Valid @RequestBody PatientSpeechService.SpeechRequest r){return ApiResponse.ok(service.speech(u,sessionId,id,r));}
 @PostMapping("/{sessionId}/cases/{id}/practice/stages") public ApiResponse<?> stages(@RequestAttribute("currentUser") User u,@PathVariable long sessionId,@PathVariable long id,@Valid @RequestBody PracticeSubmission r){return ApiResponse.ok(service.submit(u,sessionId,id,r));}
 @GetMapping("/{sessionId}/cases/{id}/practice/{practice}/feedback") public ApiResponse<?> feedback(@RequestAttribute("currentUser") User u,@PathVariable long sessionId,@PathVariable long id,@PathVariable long practice){return ApiResponse.ok(service.feedback(u,sessionId,id,practice));}
 @GetMapping("/{sessionId}/cases/{id}/reports/{index}") public ApiResponse<?> report(@RequestAttribute("currentUser") User u,@PathVariable long sessionId,@PathVariable long id,@PathVariable int index){return ApiResponse.ok(service.report(u,sessionId,id,index));}
 @PostMapping("/{sessionId}/cases/{id}/examine") public ApiResponse<?> examine(@RequestAttribute("currentUser") User u,@PathVariable long sessionId,@PathVariable long id,@RequestBody List<String> ids){return ApiResponse.ok(service.examine(u,sessionId,id,ids));}
}
