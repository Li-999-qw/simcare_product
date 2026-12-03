package com.simcare.backend.modules.cases.controller;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.application.*;
import com.simcare.backend.modules.cases.dto.*;
import com.simcare.backend.platform.web.ApiResponse;
import javax.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
@RestController @RequestMapping("/api/v1/cases") public class CaseController  {
    private final CaseService service;
    private final ReportFiles reportFiles=new ReportFiles();
    private final CaseMediaService media;
    private final CaseDocumentService documents;
    public CaseController(CaseService service,CaseMediaService media,CaseDocumentService documents) {
        this.service=service;
        this.media=media;
        this.documents=documents;
    }
    @GetMapping public ApiResponse<?> list(@RequestAttribute("currentUser") User u,@RequestParam(defaultValue="") String keyword,@RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size) {
        return ApiResponse.ok(service.list(u,keyword,page,size));
    }
    @GetMapping("/metadata") public ApiResponse<?> metadata(@RequestAttribute("currentUser") User u) {
        return ApiResponse.ok(service.metadata(u));
    }
    @GetMapping("/{id}") public ApiResponse<?> detail(@RequestAttribute("currentUser") User u,@PathVariable long id) {
        return ApiResponse.ok(service.detail(u,id));
    }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public ApiResponse<?> create(@RequestAttribute("currentUser") User u,@Valid @RequestBody CaseDraft d) {
        return ApiResponse.ok(service.create(u,d));
    }
    @PutMapping("/{id}") public ApiResponse<?> update(@RequestAttribute("currentUser") User u,@PathVariable long id,@Valid @RequestBody CaseDraft d) {
        return ApiResponse.ok(service.save(u,id,d));
    }
    @DeleteMapping("/{id}") public ApiResponse<?> delete(@RequestAttribute("currentUser") User u,@PathVariable long id) {
        service.delete(u,id);
        return ApiResponse.ok(null);
    }
    @PutMapping("/{id}/publication") public ApiResponse<?> publish(@RequestAttribute("currentUser") User u,@PathVariable long id,@Valid @RequestBody PublishRequest d) {
        service.publish(u,id,d);
        return ApiResponse.ok(null);
    }
    @PostMapping("/report-media") public ApiResponse<?> reportUpload(@RequestAttribute("currentUser") User u,@Valid @RequestBody FileRequest d) {
        service.teacher(u);return ApiResponse.ok(reportFiles.save(u.id,d));
    }
    @GetMapping("/report-media/{key}") public ApiResponse<?> reportFile(@RequestAttribute("currentUser") User u,@PathVariable String key) {
        service.teacher(u);return ApiResponse.ok(reportFiles.read(u.id,key));
    }
    @PostMapping("/media") public ApiResponse<?> upload(@RequestAttribute("currentUser") User u,@Valid @RequestBody FileRequest d) {
        service.teacher(u);
        return ApiResponse.ok(media.save(u.id,d));
    }
    @GetMapping("/media/{key}") public ApiResponse<?> image(@RequestAttribute("currentUser") User u,@PathVariable String key) {
        service.teacher(u);
        return ApiResponse.ok(media.read(u.id,key));
    }
    @PostMapping("/import/word") public ApiResponse<?> word(@RequestAttribute("currentUser") User u,@Valid @RequestBody FileRequest d) {
        service.teacher(u);
        return ApiResponse.ok(documents.word(d));
    }
    @PostMapping("/import/scores") public ApiResponse<?> excel(@RequestAttribute("currentUser") User u,@Valid @RequestBody FileRequest d) {
        service.teacher(u);
        return ApiResponse.ok(documents.excel(d));
    }
    @GetMapping("/templates/word") public ApiResponse<?> wordTemplate(@RequestAttribute("currentUser") User u) {
        service.teacher(u);
        return ApiResponse.ok(documents.wordTemplate());
    }
    @SuppressWarnings("unchecked") @GetMapping("/templates/scores") public ApiResponse<?> excelTemplate(@RequestAttribute("currentUser") User u) {
        return ApiResponse.ok(documents.excelTemplate((java.util.List<java.util.Map<String,Object>>)service.metadata(u).get("dimensions")));
    }
}
