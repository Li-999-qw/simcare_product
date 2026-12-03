package com.simcare.backend.modules.exams.application;

import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.exams.dto.ManualScoreRequest;
import com.simcare.backend.platform.time.BeijingTime;
import com.simcare.backend.platform.web.ApiException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.*;

@Service
public class ManualScoreService {
 private final ExamResultsService results;
 private final JdbcTemplate db;
 public ManualScoreService(ExamResultsService results,JdbcTemplate db){this.results=results;this.db=db;}
 public Map<String,Object> read(User user,long attempt){
  Map<String,Object> data=results.detail(user,attempt);
  List<Map<String,Object>> heads=db.queryForList("SELECT id,version,total_score total FROM exam_manual_review WHERE attempt_id=? AND is_delete=0",attempt);
  Map<String,Object> manual=new LinkedHashMap<>();manual.put("version",0);manual.put("items",Collections.emptyList());
  if(!heads.isEmpty()){
   Map<String,Object> h=heads.get(0);manual.put("version",h.get("version"));manual.put("total",h.get("total"));
   manual.put("items",db.queryForList("SELECT stage_index stage,CAST(score_item_id AS CHAR) id,score,remark FROM exam_manual_score WHERE review_id=? AND is_delete=0 ORDER BY stage_index,id",h.get("id")));
  }
  data.put("manual",manual);return data;
 }
 @SuppressWarnings("unchecked")
 public static Map<String,BigDecimal> validate(ManualScoreRequest request,Map<String,Object> data){
  if(request==null||request.version==null||request.version<0||request.items==null)throw invalid("评分数据不完整");
  Map<String,BigDecimal> rubric=new LinkedHashMap<>();
  Map<String,Object> feedback=(Map<String,Object>)data.get("feedback");
  for(Map<String,Object> stage:(List<Map<String,Object>>)feedback.get("stages")){
   if("UNAVAILABLE".equals(stage.get("status")))throw invalid("阶段评分标准尚未就绪，请稍后重试");
   for(Map<String,Object> item:(List<Map<String,Object>>)stage.get("items"))rubric.put(stage.get("index")+":"+item.get("id"),new BigDecimal(item.get("maxScore").toString()));
  }
  if(rubric.isEmpty())throw invalid("本次答卷没有可评分项目");
  Set<String> seen=new HashSet<>();
  for(ManualScoreRequest.Item item:request.items){
   if(item==null)throw invalid("评分项无效");
   String key=item.stage+":"+item.id;BigDecimal max=rubric.get(key);
   if(max==null||!seen.add(key))throw invalid("评分项不匹配或重复，请刷新页面");
   if(item.score==null||item.score.signum()<0||item.score.compareTo(max)>0||item.score.stripTrailingZeros().scale()>2)throw invalid("每项得分须在零分至满分之间，最多两位小数");
   if(item.remark!=null&&item.remark.length()>2000)throw invalid("单项评语不能超过2000字");
  }
  if(seen.size()!=rubric.size())throw invalid("请完成所有阶段的评分项后提交");
  return rubric;
 }
 private static ApiException invalid(String message){return new ApiException(400,"INVALID_MANUAL_SCORE",message);}
 @Transactional
 public Map<String,Object> save(User user,long attempt,ManualScoreRequest request){
  // Check ownership before taking a lock; serialize concurrent submissions for this attempt.
  results.detail(user,attempt);
  Map<String,Object> a=db.queryForMap("SELECT exam_id,student_id FROM exam_attempt WHERE id=? AND is_delete=0 FOR UPDATE",attempt);
  Map<String,BigDecimal> rubric=validate(request,results.detail(user,attempt));
  List<Map<String,Object>> heads=db.queryForList("SELECT id,version FROM exam_manual_review WHERE attempt_id=? AND is_delete=0",attempt);
  int version=heads.isEmpty()?0:((Number)heads.get(0).get("version")).intValue();
  if(request.version!=version)throw new ApiException(409,"MANUAL_SCORE_CONFLICT","评分已在其他页面更新，请重新打开后再提交");
  BigDecimal total=BigDecimal.ZERO;for(ManualScoreRequest.Item item:request.items)total=total.add(item.score);
  java.time.LocalDateTime now=BeijingTime.now();
  if(heads.isEmpty())db.update("INSERT INTO exam_manual_review(exam_id,attempt_id,student_id,total_score,version,create_user_id,create_time,update_time) VALUES(?,?,?,?,1,?,?,?)",a.get("exam_id"),attempt,a.get("student_id"),total,user.id,now,now);
  else db.update("UPDATE exam_manual_review SET total_score=?,version=version+1,update_time=? WHERE id=?",total,now,heads.get(0).get("id"));
  Long review=db.queryForObject("SELECT id FROM exam_manual_review WHERE attempt_id=?",Long.class,attempt);
  for(ManualScoreRequest.Item item:request.items)db.update("INSERT INTO exam_manual_score(review_id,stage_index,score_item_id,score,max_score,remark,create_user_id,create_time,update_time) VALUES(?,?,?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE score=VALUES(score),max_score=VALUES(max_score),remark=VALUES(remark),update_time=VALUES(update_time)",review,item.stage,Long.valueOf(item.id),item.score,rubric.get(item.stage+":"+item.id),item.remark==null?"":item.remark.trim(),user.id,now,now);
  Map<String,Object> saved=new LinkedHashMap<>();saved.put("version",version+1);saved.put("total",total);return saved;
 }
}
