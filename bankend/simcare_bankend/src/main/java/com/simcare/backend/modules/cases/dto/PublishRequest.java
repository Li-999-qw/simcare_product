package com.simcare.backend.modules.cases.dto;
import javax.validation.constraints.*;
public class PublishRequest  {
    @NotNull public Boolean published;
    @Min(0) public int version;
}
