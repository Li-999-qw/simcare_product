package com.simcare.backend.modules.cases.dto;

import java.util.*;
import javax.validation.Valid;
import javax.validation.constraints.*;

/** Report content belongs to a scene and is saved in the case transaction. */
public class ReportDraft {
    @Pattern(regexp="[1-9][0-9]{0,18}") public String id;
    @NotBlank @Pattern(regexp="check|test") public String kind;
    @NotBlank @Size(max=200) public String title;
    @Size(max=200) public String subtitle,exam,area;
    @Size(max=64) public String number,sampleId,operator,reviewer,barcode;
    @Size(max=128) public String department,sample;
    @Size(max=500) public String diagnosis,note;
    @Size(max=10) public String date;
    @Size(max=19) public String collected,received,reported;
    @Size(max=10000) public String findings,conclusion;
    @NotNull @Size(max=4) @Valid public List<Asset> images=new ArrayList<>();
    @NotNull @Size(max=20) @Valid public List<Series> series=new ArrayList<>();
    @NotNull @Size(max=500) @Valid public List<Item> rows=new ArrayList<>();
    public static class Asset {
        @Pattern(regexp="[1-9][0-9]{0,18}") public String id;
        @NotBlank @Size(max=200) public String name;
        @NotBlank @Size(max=100) public String key;
    }
    public static class Series {
        @Pattern(regexp="[1-9][0-9]{0,18}") public String id;
        @NotBlank @Size(max=200) public String name;
        @NotBlank @Pattern(regexp="CT|MR|US|DX|CR|XA|OT") public String modality;
        @Size(max=64) public String direction;
        @NotNull @Size(min=1,max=500) @Valid public List<Asset> files=new ArrayList<>();
    }
    public static class Item {
        @Pattern(regexp="[1-9][0-9]{0,18}") public String id;
        @NotBlank @Size(max=200) public String name;
        @Size(max=64) public String code,unit;
        @Size(max=500) public String result;
        @Size(max=200) public String reference;
    }
}
