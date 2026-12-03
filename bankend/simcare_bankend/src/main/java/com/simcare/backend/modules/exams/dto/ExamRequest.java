package com.simcare.backend.modules.exams.dto;
import javax.validation.constraints.*;
import java.time.LocalDate;
public class ExamRequest {
 @NotBlank @Size(max=100) public String name;
 @NotNull @Positive public Long groupId;
 @NotNull @Positive public Long caseId;
 @NotNull public LocalDate endDate;
 @NotNull @Min(1) @Max(1440) public Integer duration;
}
