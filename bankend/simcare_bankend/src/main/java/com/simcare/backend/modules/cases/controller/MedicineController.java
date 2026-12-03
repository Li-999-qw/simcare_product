package com.simcare.backend.modules.cases.controller;
import org.springframework.web.bind.annotation.*;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.application.MedicineService;
import com.simcare.backend.platform.web.ApiResponse;
@RestController @RequestMapping("/api/v1/cases/medicines") public class MedicineController {
 private final MedicineService service; public MedicineController(MedicineService service){this.service=service;}
 @GetMapping public ApiResponse<?> search(@RequestAttribute("currentUser") User actor,@RequestParam(defaultValue="") String keyword){return ApiResponse.ok(service.search(actor,keyword));}
}
