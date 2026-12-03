package com.simcare.backend.modules.cases.mapper;

import com.simcare.backend.platform.time.BeijingTime;
import com.simcare.backend.modules.cases.dto.ReportDraft;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.type.TypeReference;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;

/** Invoked only through an owner-checked case transaction. No client-supplied report IDs are trusted. */
public class ReportRepository {
    private final JdbcTemplate db;
    private final ObjectMapper json;
    public ReportRepository(JdbcTemplate db,ObjectMapper json) { this.db=db;this.json=json; }
    private String encode(Object value) {
        try { return json.writeValueAsString(value); } catch(Exception e) { throw new IllegalArgumentException("Invalid series",e); }
    }
    private List<ReportDraft.Asset> decode(Object value) {
        try { return json.readValue(String.valueOf(value),new TypeReference<List<ReportDraft.Asset>>(){}); }
        catch(Exception e) { throw new IllegalStateException("Invalid stored series",e); }
    }
    private Object day(String v) { return v==null||v.isEmpty()?null:java.time.LocalDate.parse(v); }
    private Object time(String v) { return v==null||v.isEmpty()?null:java.time.LocalDateTime.parse(v.replace(' ','T')); }
    public void save(long scene,List<ReportDraft> reports) {
        ChildRows checks=new ChildRows(db,"check_report","process_id",scene);
        ChildRows tests=new ChildRows(db,"test_report","process_id",scene);
        int order=0;
        for(ReportDraft r:reports) {
            if("check".equals(r.kind)) {
                long report=checks.put(r.id,"sort_number,report_name,report_number,exam_area,department,check_date,check_item,image_show,image_conclusion,test_time,receive_time,report_time,test_person_name,check_person_name,note",++order,r.title,r.number,r.area,r.department,day(r.date),r.exam,r.findings,r.conclusion,time(r.collected),time(r.received),time(r.reported),r.operator,r.reviewer,r.note);
                ChildRows images=new ChildRows(db,"check_key_image","check_id",report);
                int imageOrder=0;
                for(ReportDraft.Asset a:r.images) images.put(a.id,"image_number,image_url,image_path,note",++imageOrder,"/api/v1/cases/report-media/"+a.key,a.key,a.name);
                images.finish();
                ChildRows series=new ChildRows(db,"check_image_series","check_id",report);
                int seriesOrder=0;
                for(ReportDraft.Series item:r.series) series.put(item.id,"sort_number,series_name,image_modal,direction,image_url,image_directory,image_directory_url,image_name_list",++seriesOrder,item.name,item.modality,item.direction,item.files.isEmpty()?null:"/api/v1/cases/report-media/"+item.files.get(0).key,"uploads/reports","/api/v1/cases/report-media/",encode(item.files));
                series.finish();
            } else {
                long report=tests.put(r.id,"sort_number,report_name,test_name,test_number,specimen_type,specimen_number,report_diagnosis,department,test_date,sample_date,receive_time,report_time,test_person_name,check_person_name,report_code,note",++order,r.title,r.subtitle,r.number,r.sample,r.sampleId,r.diagnosis,r.department,day(r.date),time(r.collected),time(r.received),time(r.reported),r.operator,r.reviewer,r.barcode,r.note);
                ChildRows items=new ChildRows(db,"test_item","test_id",report);
                int itemOrder=0;
                for(ReportDraft.Item item:r.rows) items.put(item.id,"sort_number,test_item_name,abbreviation,test_result,test_reference_range,test_unit",++itemOrder,item.name,item.code,item.result,item.reference,item.unit);
                items.finish();
            }
        }
        for(String report:checks.removed()) deleteReportChildren("check",report);
        for(String report:tests.removed()) deleteReportChildren("test",report);
        checks.finish(); tests.finish();
    }
    private void deleteReportChildren(String kind,String report) {
        if("check".equals(kind)) {
            db.update("UPDATE check_key_image SET update_time=?,is_delete=1 WHERE check_id=? AND is_delete=0",BeijingTime.now(),report);
            db.update("UPDATE check_image_series SET update_time=?,is_delete=1 WHERE check_id=? AND is_delete=0",BeijingTime.now(),report);
        } else db.update("UPDATE test_item SET update_time=?,is_delete=1 WHERE test_id=? AND is_delete=0",BeijingTime.now(),report);
    }
    public void deleteScene(long scene) {
        save(scene,Collections.emptyList());
    }
    public List<ReportDraft> load(Object scene) {
        List<ReportDraft> result=new ArrayList<>();
        for(Map<String,Object> row:db.queryForList("SELECT CAST(id AS CHAR) id,report_name title,report_number number,exam_area area,department,DATE_FORMAT(check_date,'%Y-%m-%d') date,check_item exam,image_show findings,image_conclusion conclusion,DATE_FORMAT(test_time,'%Y-%m-%dT%H:%i:%s') collected,DATE_FORMAT(receive_time,'%Y-%m-%dT%H:%i:%s') received,DATE_FORMAT(report_time,'%Y-%m-%dT%H:%i:%s') reported,test_person_name operator,check_person_name reviewer,note FROM check_report WHERE process_id=? AND is_delete=0 ORDER BY sort_number,id",scene)) {
            Object id=row.get("id");ReportDraft r=json.convertValue(row,ReportDraft.class);r.kind="check";
            for(Map<String,Object> a:db.queryForList("SELECT CAST(id AS CHAR) id,image_path `key`,note name FROM check_key_image WHERE check_id=? AND is_delete=0 ORDER BY image_number,id",id))r.images.add(json.convertValue(a,ReportDraft.Asset.class));
            for(Map<String,Object> s:db.queryForList("SELECT CAST(id AS CHAR) id,series_name name,image_modal modality,direction,image_name_list files FROM check_image_series WHERE check_id=? AND is_delete=0 ORDER BY sort_number,id",id)) {
                Object files=s.remove("files");ReportDraft.Series series=json.convertValue(s,ReportDraft.Series.class);series.files=decode(files);r.series.add(series);
            }
            result.add(r);
        }
        for(Map<String,Object> row:db.queryForList("SELECT CAST(id AS CHAR) id,report_name title,test_name subtitle,test_number number,specimen_type sample,specimen_number sampleId,report_diagnosis diagnosis,department,DATE_FORMAT(test_date,'%Y-%m-%d') date,DATE_FORMAT(sample_date,'%Y-%m-%dT%H:%i:%s') collected,DATE_FORMAT(receive_time,'%Y-%m-%dT%H:%i:%s') received,DATE_FORMAT(report_time,'%Y-%m-%dT%H:%i:%s') reported,test_person_name operator,check_person_name reviewer,report_code barcode,note FROM test_report WHERE process_id=? AND is_delete=0 ORDER BY sort_number,id",scene)) {
            Object id=row.get("id");ReportDraft r=json.convertValue(row,ReportDraft.class);r.kind="test";
            for(Map<String,Object> i:db.queryForList("SELECT CAST(id AS CHAR) id,test_item_name name,abbreviation code,test_result result,test_reference_range reference,test_unit unit FROM test_item WHERE test_id=? AND is_delete=0 ORDER BY sort_number,id",id))r.rows.add(json.convertValue(i,ReportDraft.Item.class));
            result.add(r);
        }
        return result;
    }
    /** Evaluation needs text only; preserve the same check-then-test report ordering as load(). */
    public List<ReportDraft> loadForEvaluation(Object scene,Set<Integer> viewed) {
        List<ReportDraft> result=new ArrayList<>();
        for(Map<String,Object> row:db.queryForList("SELECT CAST(id AS CHAR) id,report_name title,check_item exam,image_show findings,image_conclusion conclusion FROM check_report WHERE process_id=? AND is_delete=0 ORDER BY sort_number,id",scene)) {
            ReportDraft r=json.convertValue(row,ReportDraft.class);r.kind="check";result.add(r);
        }
        for(Map<String,Object> row:db.queryForList("SELECT CAST(id AS CHAR) id,report_name title,test_name subtitle FROM test_report WHERE process_id=? AND is_delete=0 ORDER BY sort_number,id",scene)) {
            ReportDraft r=json.convertValue(row,ReportDraft.class);r.kind="test";

            result.add(r);
        }
        return result;
    }
    public void deleteCase(long caseId) {
        for(String table:Arrays.asList("check_key_image","check_image_series"))db.update("UPDATE "+table+" a JOIN check_report r ON r.id=a.check_id JOIN case_desgin_process p ON p.id=r.process_id SET a.update_time=?,a.is_delete=1 WHERE p.case_id=? AND a.is_delete=0",BeijingTime.now(),caseId);
        db.update("UPDATE test_item a JOIN test_report r ON r.id=a.test_id JOIN case_desgin_process p ON p.id=r.process_id SET a.update_time=?,a.is_delete=1 WHERE p.case_id=? AND a.is_delete=0",BeijingTime.now(),caseId);
        for(String table:Arrays.asList("check_report","test_report"))db.update("UPDATE "+table+" r JOIN case_desgin_process p ON p.id=r.process_id SET r.update_time=?,r.is_delete=1 WHERE p.case_id=? AND r.is_delete=0",BeijingTime.now(),caseId);
    }
}
