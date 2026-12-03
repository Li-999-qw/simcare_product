package com.simcare.backend.modules.exams.dto;
import java.math.BigDecimal;
import java.util.List;
public class ManualScoreRequest {
 public Integer version;
 public List<Item> items;
 public static class Item {
  public Integer stage;
  public String id;
  public BigDecimal score;
  public String remark;
 }
}
