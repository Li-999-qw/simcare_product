package com.simcare.backend.modules.cases.dto;
import javax.validation.constraints.*;
public class FileRequest  {
    @NotBlank @Size(max=200) public String name;
    @NotBlank @Size(max=6990600) public String content;
}
