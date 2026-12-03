package com.simcare.backend.modules.cases.application;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.dto.*;
import com.simcare.backend.modules.cases.mapper.CaseRepository;
import com.simcare.backend.platform.web.ApiException;
import java.math.BigDecimal;
import java.util.*;
import javax.validation.Validator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service public class CaseService  {
    private final CaseRepository repository;
    private final CaseMediaService media;
    private final Validator validator;
    public CaseService(CaseRepository repository,CaseMediaService media,Validator validator) {
        this.repository=repository;
        this.media=media;
        this.validator=validator;
    }
    public void teacher(User actor) {
        if(actor.deleted||actor.permissionId!=200)throw new ApiException(403,"TEACHER_REQUIRED","仅教师账号可管理案例");
    }
    public Map<String,Object> list(User actor,String keyword,int page,int size) {
        teacher(actor);
        if(page<1||size<1||size>100||keyword.length()>200)throw invalid("查询条件不正确");
        return repository.list(actor.id,keyword.trim(),page,size);
    }
    public Map<String,Object> metadata(User actor) {
        teacher(actor);
        Map<String,Object> r=new LinkedHashMap<>();
        r.put("dimensions",repository.dimensions());
        r.put("bodyItems",repository.bodyItems());
        return r;
    }
    public CaseDraft detail(User actor,long id) {
        teacher(actor);
        return repository.detail(actor.id,id);
    }
    public CaseDraft evaluationDetail(User actor,long id,PracticeEvaluationRequest request) {
        teacher(actor);
        return repository.evaluationDetail(actor.id,id,request.stageIndex,!request.examinations.isEmpty(),!request.applied.isEmpty(),new HashSet<>(request.viewedReports));
    }
    public void validate(User actor,CaseDraft d) {
        teacher(actor);
        if(d==null||!validator.validate(d).isEmpty())throw invalid("请检查必填字段、长度和数值范围");
        Set<String> dimensions=new HashSet<>();
        for(Map<String,Object> row:repository.dimensions())dimensions.add((String)row.get("name"));
        BigDecimal total=BigDecimal.ZERO;
        for(CaseDraft.Score s:d.scores) {
            if(!dimensions.contains(s.dimension))throw invalid("评分维度已失效，请刷新后重试");
            BigDecimal score=new BigDecimal(s.value);
            if(score.signum()<=0||score.compareTo(new BigDecimal("100"))>0)throw invalid("每项满分必须大于0且不超过100");
            total=total.add(score);
            if(s.stage>d.scenes.size())throw invalid("评分项目标阶段不存在");
        }
        if(total.compareTo(new BigDecimal("100"))!=0)throw invalid("评分总分必须为100分");
        Map<String,String> defaults=new HashMap<>();
        for(Map<String,Object> row:repository.bodyItems())defaults.put((String)row.get("id"),(String)row.get("defaultValue"));
        Set<String> seen=new HashSet<>();
        for(CaseDraft.BodyValue b:d.bodyValues)if(!defaults.containsKey(b.itemId)||!seen.add(b.itemId))throw invalid("体检项目无效或重复");
        d.bodyValues.removeIf(b->Objects.equals(b.value,defaults.get(b.itemId)));
        media.validate(actor.id,d.info.cover);
        media.validate(actor.id,d.patient.photo);
        ReportFiles files=new ReportFiles();
        for(CaseDraft.Scene s:d.scenes) {
            media.validate(actor.id,s.image);
            for(ReportDraft r:s.reports) {
                if("test".equals(r.kind)&&r.rows.isEmpty())throw invalid("请添加至少一个检验项目");
                if("check".equals(r.kind)&&(r.exam==null||r.exam.trim().isEmpty()))throw invalid("请填写检查项目");
                if("test".equals(r.kind)&&(!r.images.isEmpty()||!r.series.isEmpty()))throw invalid("检验报告不支持影像序列");
                if("check".equals(r.kind)&&!r.rows.isEmpty())throw invalid("检查报告不支持检验项目");
                try {
                    if(r.date!=null&&!r.date.isEmpty())java.time.LocalDate.parse(r.date);
                    for(String t:Arrays.asList(r.collected,r.received,r.reported))if(t!=null&&!t.isEmpty())java.time.LocalDateTime.parse(t.replace(' ','T'));
                } catch(java.time.format.DateTimeParseException ex) { throw invalid("报告日期或时间格式不正确"); }
                for(ReportDraft.Asset a:r.images) { files.validate(actor.id,a.key);if(a.key.endsWith(".dcm"))throw invalid("关键影像请选择图片，DICOM请放入序列"); }
                int count=0;
                for(ReportDraft.Series series:r.series)for(ReportDraft.Asset a:series.files) { files.validate(actor.id,a.key);if(++count>500)throw invalid("每份报告最多500个序列文件"); }
            }
        }
    }
    public static ApiException invalid(String message) {
        return new ApiException(400,"INVALID_CASE",message);
    }
    @Transactional public CaseDraft save(User actor,Long id,CaseDraft d) {
        teacher(actor);
        if (id != null) repository.require(actor.id, id, true);
        validate(actor,d);
        long saved=repository.save(actor.id,id,d);
        CaseDraft result=repository.detail(actor.id,saved);
        return result;
    }
    @Transactional public Map<String,Object> create(User actor,CaseDraft d) {
        validate(actor,d);
        long id=repository.save(actor.id,null,d);
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("id",String.valueOf(id));
        result.put("version",0);
        return result;
    }
    @Transactional public void delete(User actor,long id) {
        teacher(actor);
        repository.delete(actor.id,id);
    }
    @Transactional public void publish(User actor,long id,PublishRequest request) {
        teacher(actor);
        if(Boolean.TRUE.equals(request.published))validate(actor,repository.detail(actor.id,id));
        repository.publish(actor.id,id,request.version,request.published);
    }
}
