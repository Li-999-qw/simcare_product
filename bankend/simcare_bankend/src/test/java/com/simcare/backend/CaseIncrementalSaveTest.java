package com.simcare.backend;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.simcare.backend.modules.cases.dto.*;
import com.simcare.backend.modules.cases.mapper.CaseRepository;
import com.simcare.backend.platform.web.ApiException;
import java.io.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

/** Explicit local database regression. All fixture changes are rolled back. */
@EnabledIfSystemProperty(named="case.db.integration", matches="true")
class CaseIncrementalSaveTest {
    @Test void preservesIdsUpdatesInPlaceAndDeletesOnlyRemovedRecords() throws Exception {
        Properties config=new Properties();
        try(InputStream in=new FileInputStream("application-local.properties")) { config.load(in); }
        DriverManagerDataSource source=new DriverManagerDataSource(
            config.getProperty("SIMCARE_DB_URL","jdbc:mysql://172.19.126.82:3306/simcare_database?connectionTimeZone=UTC"),
            config.getProperty("SIMCARE_DB_USERNAME","root"),config.getProperty("SIMCARE_DB_PASSWORD"));
        JdbcTemplate db=new JdbcTemplate(source);
        TransactionTemplate transaction=new TransactionTemplate(new DataSourceTransactionManager(source));
        transaction.execute(status -> {
            status.setRollbackOnly();
            db.execute("SET SESSION time_zone='+00:00'");
            CaseRepository repo=new CaseRepository(db,new ObjectMapper());
            long owner=db.queryForObject("SELECT id FROM sys_user WHERE permission_id=200 AND is_delete=0 LIMIT 1",Long.class);
            CaseDraft draft=fixture();
            String bodyId=String.valueOf(repo.bodyItems().get(0).get("id"));
            CaseDraft.BodyValue body=new CaseDraft.BodyValue(); body.itemId=bodyId; body.value="fixture"; draft.bodyValues.add(body);
            long id=repo.save(owner,null,draft);
            java.time.LocalDateTime created=db.queryForObject("SELECT create_time FROM case_desing_info WHERE id=?",(rs,n)->rs.getObject(1,java.time.LocalDateTime.class),id);
            assertTrue(Math.abs(java.time.Duration.between(created,java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Shanghai"))).getSeconds())<10,"create_time must be current Beijing time");
            CaseDraft loaded=repo.detail(owner,id);
            CaseDraft legacy=fixture();
            assertThrows(ApiException.class,()->repo.save(owner,id,legacy));
            Object patient=repo.require(owner,id,false).get("patientId");
            String scene=loaded.scenes.get(0).id, score=loaded.scores.get(0).id;
            String check=loaded.scenes.get(0).reports.get(0).id, lab=loaded.scenes.get(0).reports.get(1).id;
            String image=loaded.scenes.get(0).reports.get(0).images.get(0).id;
            String series=loaded.scenes.get(0).reports.get(0).series.get(0).id;
            String item=loaded.scenes.get(0).reports.get(1).rows.get(0).id;
            Long bodyRow=db.queryForObject("SELECT id FROM body_item_value WHERE case_id=? AND is_delete=0",Long.class,id);
            Object[][] audited={{"case_desing_info",id},{"case_design_patient_info",patient},{"case_desgin_process",scene},{"check_report",check},{"test_report",lab},{"check_key_image",image},{"check_image_series",series},{"test_item",item},{"body_item_value",bodyRow}};
            for(Object[] entry:audited) {
                DatabaseTimeTest.assertCurrent(db,(String)entry[0],entry[1],"create_time");
                DatabaseTimeTest.assertCurrent(db,(String)entry[0],entry[1],"update_time");
                db.update("UPDATE "+entry[0]+" SET update_time=? WHERE id=?",java.time.LocalDateTime.of(2020,1,1,0,0),entry[1]);
            }
            DatabaseTimeTest.assertCurrent(db,"case_design_score_item",score,"create_time");
            for(int n=0;n<2;n++) {
                loaded.patient.name="changed"+n;
                loaded.scenes.get(0).name="renamed"+n;
                loaded.scenes.get(0).reports.get(1).rows.get(0).result="9."+n;
                loaded.bodyValues.get(0).value="changed"+n;
                repo.save(owner,id,loaded); loaded=repo.detail(owner,id);
                assertEquals(scene,loaded.scenes.get(0).id); assertEquals(score,loaded.scores.get(0).id);
                assertEquals(check,loaded.scenes.get(0).reports.get(0).id); assertEquals(lab,loaded.scenes.get(0).reports.get(1).id);
                assertEquals(image,loaded.scenes.get(0).reports.get(0).images.get(0).id);
                assertEquals(series,loaded.scenes.get(0).reports.get(0).series.get(0).id);
                assertEquals(item,loaded.scenes.get(0).reports.get(1).rows.get(0).id);
                assertEquals(patient,repo.require(owner,id,false).get("patientId"));
                assertEquals(bodyRow,db.queryForObject("SELECT id FROM body_item_value WHERE case_id=? AND is_delete=0",Long.class,id));
                assertEquals(2,db.queryForObject("SELECT COUNT(*) FROM case_desgin_process WHERE case_id=?",Integer.class,id));
                assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM test_report WHERE process_id=?",Integer.class,scene));
                assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM test_item WHERE test_id=?",Integer.class,lab));
                assertEquals("changed"+n,loaded.patient.name);
                assertEquals("9."+n,loaded.scenes.get(0).reports.get(1).rows.get(0).result);
                assertEquals(created,DatabaseTimeTest.read(db,"case_desing_info",id,"create_time"));
                for(Object[] entry:audited) DatabaseTimeTest.assertCurrent(db,(String)entry[0],entry[1],"update_time");
            }
            Collections.reverse(loaded.scenes); loaded.scores.get(0).stage=2;
            repo.save(owner,id,loaded); loaded=repo.detail(owner,id);
            assertEquals(scene,loaded.scenes.get(1).id); assertEquals(2,loaded.scores.get(0).stage);
            // Foreign IDs and duplicate IDs must not become updates or inserts.
            long another=repo.save(owner,null,fixture());
            CaseDraft foreign=repo.detail(owner,another);
            CaseDraft invalid=repo.detail(owner,id);
            invalid.scenes.get(0).id=foreign.scenes.get(0).id;
            assertThrows(ApiException.class,()->repo.save(owner,id,invalid));
            invalid.scenes=Arrays.asList(invalid.scenes.get(1),invalid.scenes.get(1));
            assertThrows(ApiException.class,()->repo.save(owner,id,invalid));
            // In this direct repository test exceptions don't automatically roll back: reload version.
            loaded=repo.detail(owner,id);
            CaseDraft.Scene retained=loaded.scenes.stream().filter(s->scene.equals(s.id)).findFirst().get();
            retained.reports.get(0).images.clear();
            retained.reports.get(1).rows.get(0).result="10";
            ReportDraft.Item added=new ReportDraft.Item(); added.name="RBC"; added.result="4.5"; retained.reports.get(1).rows.add(added);
            repo.save(owner,id,loaded); loaded=repo.detail(owner,id);
            assertEquals(1,db.queryForObject("SELECT is_delete FROM check_key_image WHERE id=?",Integer.class,image));
            assertEquals(2,db.queryForObject("SELECT COUNT(*) FROM test_item WHERE test_id=? AND is_delete=0",Integer.class,lab));
            loaded.scenes.removeIf(s->scene.equals(s.id)); loaded.scores.get(0).stage=1; loaded.bodyValues.clear();
            repo.save(owner,id,loaded);
            for(String[] entry:new String[][]{{"case_desgin_process",scene},{"check_report",check},{"test_report",lab},{"check_image_series",series},{"test_item",item}})
                assertEquals(1,db.queryForObject("SELECT is_delete FROM "+entry[0]+" WHERE id=?",Integer.class,entry[1]));
            assertEquals(1,db.queryForObject("SELECT is_delete FROM body_item_value WHERE id=?",Integer.class,bodyRow));
            assertEquals(0,db.queryForObject("SELECT is_delete FROM case_design_score_item WHERE id=?",Integer.class,score));
            return null;
        });
    }
    private CaseDraft fixture() {
        CaseDraft d=new CaseDraft(); d.info.name="incremental-test"; d.info.subject="test"; d.info.type="INTERNAL"; d.info.objectives="test"; d.info.overview="test";
        d.patient.name="fixture"; d.patient.complaint="fixture";
        for(String name:Arrays.asList("first","second")) { CaseDraft.Scene s=new CaseDraft.Scene();s.name=name;s.status="test";d.scenes.add(s); }
        CaseDraft.Score score=new CaseDraft.Score();score.dimension="问诊";score.name="history";score.value="100";score.stage=1;score.detail="test";d.scores.add(score);
        ReportDraft check=new ReportDraft();check.kind="check";check.title="check";check.exam="CT";
        check.date="2026-11-16";check.collected="2026-11-16T15:00:00";
        ReportDraft.Asset image=new ReportDraft.Asset();image.name="image.png";image.key="fixture.png";check.images.add(image);
        ReportDraft.Series series=new ReportDraft.Series();series.name="series";series.modality="CT";series.files.add(image);check.series.add(series);
        ReportDraft lab=new ReportDraft();lab.kind="test";lab.title="test";lab.subtitle="CBC";
        ReportDraft.Item item=new ReportDraft.Item();item.name="WBC";item.result="8";lab.rows.add(item);
        d.scenes.get(0).reports.add(check);d.scenes.get(0).reports.add(lab);return d;
    }
}
