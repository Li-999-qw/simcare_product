package com.simcare.backend.modules.exams.application;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.exams.dto.ExamRequest;
import com.simcare.backend.modules.exams.mapper.ExamRepository;
import com.simcare.backend.platform.web.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class ExamService {
 private final ExamRepository repository;
 public ExamService(ExamRepository repository){this.repository=repository;}
 private void teacher(User u){if(u.permissionId!=200)throw new ApiException(403,"FORBIDDEN","仅教师可管理考试");}
 public Object list(User u,String keyword,int page,int size){teacher(u);if(page<1||size<1||size>100||keyword.length()>100)throw new ApiException(400,"INVALID_QUERY","查询参数无效");return repository.list(u.id,keyword.trim(),page,size);}
 public Object options(User u,boolean group,String keyword){teacher(u);if(keyword.length()>100)throw new ApiException(400,"INVALID_QUERY","查询内容过长");return repository.options(u.id,group,keyword.trim());}
 @Transactional public void save(User u,Long id,ExamRequest r){
  teacher(u);
  if(id!=null){
   // Serialize binding changes with StudentExamService.start's exam row lock.
   java.util.Map<String,Object> existing=repository.lock(u.id,id);
   if(existing==null)throw new ApiException(404,"EXAM_NOT_FOUND","考试不存在或无权访问");
   boolean changed=((Number)existing.get("teaching_group_id")).longValue()!=r.groupId.longValue()
       ||((Number)existing.get("case_id")).longValue()!=r.caseId.longValue();
   if(changed&&repository.hasAttempts(id))throw new ApiException(409,"EXAM_BINDING_LOCKED","已有学生开始考试，不能更换教学组或案例");
  }
  if(!repository.ownedBinding(u.id,r.groupId,true)||!repository.ownedBinding(u.id,r.caseId,false))throw new ApiException(400,"INVALID_BINDING","请选择有效且属于您的教学组和案例");
  if(id==null)repository.insert(u.id,r);
  else if(repository.update(u.id,id,r)==0)throw new ApiException(404,"EXAM_NOT_FOUND","考试不存在或无权访问");
 }
 @Transactional public void delete(User u,long id){teacher(u);if(repository.delete(u.id,id)==0)throw new ApiException(404,"EXAM_NOT_FOUND","考试不存在或无权访问");}
}
