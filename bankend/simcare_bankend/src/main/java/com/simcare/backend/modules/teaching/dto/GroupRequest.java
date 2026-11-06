package com.simcare.backend.modules.teaching.dto;

import javax.validation.constraints.*;
public class GroupRequest {
    @NotBlank @Size(max=128) public String name;
    @Size(max=500) public String note;
    @NotBlank @Size(max=32) public String iconKey;
    @Size(max=2800000) public String iconImage;
}
