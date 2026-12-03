package com.simcare.backend.modules.exams.controller;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.exams.application.StudentExamService;
import com.simcare.backend.modules.cases.application.*;
import com.simcare.backend.modules.cases.dto.PracticeSubmission;
import com.simcare.backend.platform.web.ApiResponse;
import javax.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/student/exams")
public class StudentExamController {
 private final StudentExamService service;
 public StudentExamController(StudentExamService service){this.service=service;}
 @GetMapping("/results") public ApiResponse<?> results(@RequestAttribute("currentUser") User u){return ApiResponse.ok(service.results(u));}
 @GetMapping public ApiResponse<?> list(@RequestAttribute("currentUser") User u,@RequestParam(defaultValue="") String keyword,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="10") int size,@RequestParam(defaultValue="") String status){return ApiResponse.ok(service.list(u,keyword,page,size,status));}
 @PostMapping("/{exam}/start") public ApiResponse<?> start(@RequestAttribute("currentUser") User u,@PathVariable long exam){return ApiResponse.ok(service.start(u,exam));}
 @GetMapping("/{exam}/cases/{id}") public ApiResponse<?> detail(@RequestAttribute("currentUser") User u,@PathVariable long exam,@PathVariable long id){return ApiResponse.ok(service.detail(u,exam,id));}
 @GetMapping("/{exam}/cases/metadata") public ApiResponse<?> metadata(@RequestAttribute("currentUser") User u,@PathVariable long exam){return ApiResponse.ok(service.metadata(u,exam));}
 @GetMapping("/{exam}/cases/medicines") public ApiResponse<?> medicines(@RequestAttribute("currentUser") User u,@PathVariable long exam,@RequestParam(defaultValue="") String keyword){return ApiResponse.ok(service.medicine(u,exam,keyword));}
 @GetMapping("/{exam}/cases/media/{key}") public ApiResponse<?> image(@RequestAttribute("currentUser") User u,@PathVariable long exam,@PathVariable String key){return ApiResponse.ok(service.file(u,exam,key,false));}
 @GetMapping("/{exam}/cases/report-media/{key}") public ApiResponse<?> file(@RequestAttribute("currentUser") User u,@PathVariable long exam,@PathVariable String key){return ApiResponse.ok(service.file(u,exam,key,true));}
 @PostMapping("/{exam}/cases/{id}/practice/conversation") public ApiResponse<?> conversation(@RequestAttribute("currentUser") User u,@PathVariable long exam,@PathVariable long id,@Valid @RequestBody PatientConversationService.Conversation r){return ApiResponse.ok(service.conversation(u,exam,id,r));}
 @PostMapping("/{exam}/cases/{id}/practice/speech") public ApiResponse<?> speech(@RequestAttribute("currentUser") User u,@PathVariable long exam,@PathVariable long id,@Valid @RequestBody PatientSpeechService.SpeechRequest r){return ApiResponse.ok(service.speech(u,exam,id,r));}
 @PostMapping("/{exam}/cases/{id}/practice/stages") public ApiResponse<?> stages(@RequestAttribute("currentUser") User u,@PathVariable long exam,@PathVariable long id,@Valid @RequestBody PracticeSubmission r){return ApiResponse.ok(service.submit(u,exam,id,r));}
 @GetMapping("/{exam}/cases/{id}/practice/{practice}/feedback") public ApiResponse<?> feedback(@RequestAttribute("currentUser") User u,@PathVariable long exam,@PathVariable long id,@PathVariable long practice){return ApiResponse.ok(service.feedback(u,exam,id,practice));}
 @GetMapping("/{exam}/cases/{id}/reports/{index}") public ApiResponse<?> report(@RequestAttribute("currentUser") User u,@PathVariable long exam,@PathVariable long id,@PathVariable int index){return ApiResponse.ok(service.report(u,exam,id,index));}
 @PostMapping("/{exam}/cases/{id}/examine") public ApiResponse<?> examine(@RequestAttribute("currentUser") User u,@PathVariable long exam,@PathVariable long id,@RequestBody List<String> ids){return ApiResponse.ok(service.examine(u,exam,id,ids));}
}
