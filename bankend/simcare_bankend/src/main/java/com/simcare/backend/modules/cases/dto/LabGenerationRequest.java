package com.simcare.backend.modules.cases.dto;

import javax.validation.constraints.*;

public class LabGenerationRequest {
    @NotBlank @Size(max=2000) public String description;
    @Min(0) @Max(2) public Integer gender;
    @Min(0) @Max(150) public Integer age;
    @Size(max=200) public String diagnosis;
    @Size(max=500) public String keywords;
    @Size(max=200) public String reportName;
}
