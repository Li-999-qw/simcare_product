package com.simcare.backend.modules.exams.application;
import java.util.*;import java.math.BigDecimal;import java.math.RoundingMode;
import org.springframework.stereotype.Service;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.exams.mapper.ExamResultsRepository;
import com.simcare.backend.modules.cases.mapper.PracticeFeedbackRepository;
import com.simcare.backend.platform.web.ApiException;
@Service
public class ExamResultsService {
 private final ExamResultsRepository repository; private final PracticeFeedbackRepository feedback;
 public ExamResultsService(ExamResultsRepository r,PracticeFeedbackRepository f){repository=r;feedback=f;}
 private void teacher(User u){if(u.deleted||u.permissionId!=200)throw new ApiException(403,"FORBIDDEN","仅教师可查看成绩统计");}
 public Object exams(User u){teacher(u);return repository.exams(u.id);}
 private List<Map<String,Object>> filter(List<Map<String,Object>> rows,String keyword,String status,String sort){
  if(keyword.length()>100||!Arrays.asList("","NOT_STARTED","IN_PROGRESS","EXPIRED","COMPLETED","PENDING","FAILED","SUCCEEDED").contains(status)||!Arrays.asList("name","scoreDesc","scoreAsc","timeDesc","timeAsc").contains(sort))throw new ApiException(400,"INVALID_QUERY","查询参数无效");
  String term=keyword.trim().toLowerCase(Locale.ROOT);List<Map<String,Object>> result=new ArrayList<>();for(Map<String,Object> row:rows){if(!(Objects.toString(row.get("studentName"),"")+" "+Objects.toString(row.get("studyId"),"")).toLowerCase(Locale.ROOT).contains(term))continue;if(!status.isEmpty()&&!status.equals(row.get("status"))&&!status.equals(row.get("aiScoreStatus")))continue;result.add(row);}
  result.sort((a,b)->{String key=sort.startsWith("score")?"aiScore":sort.startsWith("time")?"submittedAt":"studentName";Object x=a.get(key),y=b.get(key);if(x==null)return y==null?0:1;if(y==null)return -1;int n=key.equals("aiScore")?new BigDecimal(x.toString()).compareTo(new BigDecimal(y.toString())):x.toString().compareTo(y.toString());return sort.endsWith("Desc")?-n:n;});return result;
 }
 public Map<String,Object> list(User u,long exam,String keyword,String status,String sort,int page,int size){teacher(u);if(page<1||size<1||size>100)throw new ApiException(400,"INVALID_QUERY","分页参数无效");List<Map<String,Object>> all=repository.rows(u.id,exam);List<Map<String,Object>> rows=filter(all,keyword,status,sort);Map<String,Object> data=new LinkedHashMap<>();data.put("exam",repository.exam(u.id,exam));data.put("total",rows.size());int start=(int)Math.min((page-1L)*size,rows.size());data.put("items",rows.subList(start,Math.min(start+size,rows.size())));data.put("stats",stats(all));return data;}
 private Map<String,Object> stats(List<Map<String,Object>> rows){int submitted=0,pending=0,failed=0,graded=0;BigDecimal sum=BigDecimal.ZERO,min=null,max=null;for(Map<String,Object> r:rows){if("COMPLETED".equals(r.get("status")))submitted++;if("PENDING".equals(r.get("aiScoreStatus")))pending++;if("FAILED".equals(r.get("aiScoreStatus")))failed++;if("SUCCEEDED".equals(r.get("aiScoreStatus"))){BigDecimal score=new BigDecimal(r.get("aiScore").toString());graded++;sum=sum.add(score);min=min==null?score:min.min(score);max=max==null?score:max.max(score);}}Map<String,Object>s=new LinkedHashMap<>();s.put("expected",rows.size());s.put("submitted",submitted);s.put("pending",pending);s.put("failed",failed);s.put("graded",graded);s.put("average",graded==0?null:sum.divide(BigDecimal.valueOf(graded),2,RoundingMode.HALF_UP));s.put("highest",max);s.put("lowest",min);return s;}
 public Map<String,Object> detail(User u,long attempt){teacher(u);Map<String,Object> a=repository.attempt(u.id,attempt);if(!"COMPLETED".equals(a.get("status")))throw new ApiException(409,"NOT_SUBMITTED","考试尚未提交，暂不可查看答卷");Map<String,Object> result=new LinkedHashMap<>();result.put("student",a);result.put("feedback",a.get("practice_id")==null?Collections.singletonMap("stages",Collections.emptyList()):feedback.read(((Number)a.get("student_id")).longValue(),((Number)a.get("case_id")).longValue(),((Number)a.get("practice_id")).longValue()));return result;}
 public Object export(User u,long exam,String keyword,String status,String sort){teacher(u);Map<String,Object> e=repository.exam(u.id,exam);List<Map<String,Object>> rows=filter(repository.rows(u.id,exam),keyword,status,sort);List<List<String>> cells=new ArrayList<>();cells.add(Arrays.asList("学生姓名","学号","教学组","考试名称","案例","考试状态","提交时间","答题用时（秒）","AI评分"));for(Map<String,Object> r:rows){String state="SUCCEEDED".equals(r.get("aiScoreStatus"))?Objects.toString(r.get("aiScore"),""):"PENDING".equals(r.get("aiScoreStatus"))?"评分中":"FAILED".equals(r.get("aiScoreStatus"))?"评分异常":"—";String label="COMPLETED".equals(r.get("status"))?"已提交":"IN_PROGRESS".equals(r.get("status"))?"进行中":"EXPIRED".equals(r.get("status"))?"已截止":"未开始";cells.add(Arrays.asList(Objects.toString(r.get("studentName"),""),Objects.toString(r.get("studyId"),""),e.get("groupName").toString(),e.get("name").toString(),e.get("caseName").toString(),label,Objects.toString(r.get("submittedAt"),""),Objects.toString(r.get("usedSeconds"),""),state));}return ExcelResultsFile.create(cells);}

 public Map<String,Object> analytics(User u,long exam){
  teacher(u);List<Map<String,Object>> rows=repository.rows(u.id,exam);Set<String> eligible=new HashSet<>();
  for(Map<String,Object> row:rows)if("SUCCEEDED".equals(row.get("aiScoreStatus")))eligible.add(String.valueOf(row.get("attemptId")));
  Map<String,Object> result=new LinkedHashMap<>();result.put("students",rows);result.put("stats",stats(rows));result.put("items",repository.analytics(u.id,exam,eligible));return result;
 }
}
