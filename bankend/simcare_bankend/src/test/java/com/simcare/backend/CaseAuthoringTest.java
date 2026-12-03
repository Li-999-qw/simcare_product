package com.simcare.backend;
import com.simcare.backend.modules.cases.application.*;
import com.simcare.backend.modules.cases.dto.*;
import com.simcare.backend.modules.cases.mapper.CaseRepository;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.platform.web.ApiException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import javax.validation.Validation;
import java.util.*;
import java.io.*;
import java.util.zip.*;
class CaseAuthoringTest  {
    private final CaseDocumentService documents=new CaseDocumentService();
    private FileRequest file(Map<String,String> data) {
        FileRequest f=new FileRequest();
        f.name=data.get("name");
        f.content=data.get("content");
        return f;
    }
    private FileRequest replace(FileRequest file,String entry,String before,String after)throws Exception {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(ZipInputStream input=new ZipInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(file.content)));ZipOutputStream zip=new ZipOutputStream(out)) {
            ZipEntry e;
            while((e=input.getNextEntry())!=null) {
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                byte[] b=new byte[1024];
                int n;
                while((n=input.read(b))!=-1)bytes.write(b,0,n);
                byte[] result=bytes.toByteArray();
                if(e.getName().equals(entry))result=new String(result,"UTF-8").replace(before,after).getBytes("UTF-8");
                zip.putNextEntry(new ZipEntry(e.getName()));
                zip.write(result);
                zip.closeEntry();
            }
        }
        file.content=Base64.getEncoder().encodeToString(out.toByteArray());
        return file;
    }
    @Test void wordTemplateRoundTrip() {
        CaseDraft d=documents.word(file(documents.wordTemplate()));
        assertEquals(4,d.scenes.size());
        assertEquals("接诊",d.scenes.get(0).name);
        assertEquals("胸痛患者接诊",d.info.name);
        assertEquals("180",d.patient.height);
        assertEquals("80",d.patient.weight);
        assertEquals("急性肺水肿",d.info.diagnosis);
        assertFalse(d.patient.information.contains("医学知识水平："));
        try(InputStream original=getClass().getResourceAsStream("/templates/case-import-example.docx")) {
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int n;
            while((n=original.read(buffer))!=-1)bytes.write(buffer,0,n);
            assertArrayEquals(bytes.toByteArray(),Base64.getDecoder().decode(documents.wordTemplate().get("content")));
        } catch(IOException e) { throw new AssertionError(e); }
    }
    @Test void duplicateSceneRejected() throws Exception {
        FileRequest f=replace(file(documents.wordTemplate()),"word/document.xml"," 2　</w:t>"," 1　</w:t>");
        assertThrows(ApiException.class,()->documents.word(f));
    }
    @Test void suppliedDocumentImport() throws Exception {
        String path=System.getProperty("case.reference.docx");
        org.junit.jupiter.api.Assumptions.assumeTrue(path!=null);
        FileRequest f=new FileRequest();f.name="reference.docx";
        f.content=Base64.getEncoder().encodeToString(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(path)));
        CaseDraft d=documents.word(f);
        assertEquals("高原肺水肿急诊接诊与住院管理",d.info.name);
        assertEquals("EMERGENCY",d.info.type);
        assertEquals(54,d.patient.age);
        assertNull(d.patient.height);
        assertNull(d.patient.weight);
        assertEquals(4,d.scenes.size());
        assertTrue(d.patient.information.contains("语言特点："));
        assertTrue(d.patient.maritalStatus.startsWith("22岁结婚"));
        assertTrue(d.patient.maritalStatus.length()>30);
        assertFalse(d.patient.information.contains("婚姻状况："));
        assertTrue(d.scenes.get(3).teaching.contains("场景名称：出院评估"));
        assertTrue(d.scenes.get(0).opening.startsWith("医生，我上到山上"));
    }
    @Test void chestPainScoreImport() throws Exception {
        String path=System.getProperty("case.reference.xlsx");
        org.junit.jupiter.api.Assumptions.assumeTrue(path!=null);
        FileRequest f=new FileRequest();f.name="reference.xlsx";
        f.content=Base64.getEncoder().encodeToString(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(path)));
        List<CaseDraft.Score> items=documents.excel(f);
        assertEquals(20,items.size());
        assertEquals("胸痛特征与时间轴",items.get(0).name);
        assertEquals("问诊",items.get(0).dimension);
        assertEquals("接诊",items.get(0).targetStage);
        assertEquals(1,items.get(0).stage);
        assertEquals(4,items.get(19).stage);
        assertEquals(100,items.stream().mapToInt(item->Integer.parseInt(item.value)).sum());
    }
    @Test void wordRejectsExternalEntity()throws Exception {
        FileRequest f=replace(file(documents.wordTemplate()),"word/document.xml","<w:document","<!DOCTYPE root [<!ENTITY x SYSTEM \"file:///secret\">]><w:document");
        assertThrows(ApiException.class,()->documents.word(f));
    }
    @Test void excelReadsTemplateRowsAndRejectsFormula()throws Exception {
        FileRequest f=file(documents.excelTemplate(Collections.emptyList()));
        CaseDraft.Score item=documents.excel(f).get(0);
        assertEquals("腹水加重病史",item.name);
        assertEquals("问诊",item.dimension);
        assertEquals("5",item.value);
        assertEquals("接诊",item.targetStage);
        assertFalse(item.safetyCritical);
        FileRequest formula=replace(f,"xl/worksheets/sheet1.xml","<v>5</v>","<f>1+4</f><v>5</v>");
        assertThrows(ApiException.class,()->documents.excel(formula));
        try(InputStream original=getClass().getResourceAsStream("/templates/score-import-example.xlsx")) {
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int n;
            while((n=original.read(buffer))!=-1)bytes.write(buffer,0,n);
            assertArrayEquals(bytes.toByteArray(),Base64.getDecoder().decode(documents.excelTemplate(Collections.emptyList()).get("content")));
        }
    }
    @Test void wordPreservesParagraphsBreaksAndTabs() throws Exception {
        FileRequest f = replace(file(documents.wordTemplate()), "word/document.xml", "<w:t>接诊</w:t>", "<w:t>第一行</w:t><w:br/><w:t>第二行</w:t><w:tab/><w:t>第三段</w:t>");
        assertEquals("第一行\n第二行\t第三段", documents.word(f).scenes.get(0).name);
        f = replace(file(documents.wordTemplate()), "word/document.xml", "<w:t>接诊</w:t></w:r></w:p>", "<w:t>第一段</w:t></w:r></w:p><w:p><w:r><w:t>第二段</w:t></w:r></w:p>");
        assertEquals("第一段\n第二段", documents.word(f).scenes.get(0).name);
    }
    @Test void invalidFileRejected() {
        FileRequest f=new FileRequest();
        f.name="wrong.docx";
        f.content="aGVsbG8=";
        assertThrows(ApiException.class,()->documents.word(f));
    }
    private CaseDraft draft() {
        CaseDraft d=new CaseDraft();
        d.info.name="测试案例";
        d.info.subject="内科";
        d.info.type="INTERNAL";
        d.info.objectives="目标";
        d.info.overview="简介";
        d.patient.name="模拟患者";
        d.patient.complaint="测试主诉";
        CaseDraft.Scene scene=new CaseDraft.Scene();
        scene.name="接诊";
        scene.status="测试病情";
        d.scenes.add(scene);
        CaseDraft.Score score=new CaseDraft.Score();
        score.dimension="问诊";
        score.name="采集主诉";
        score.value="100";
        score.stage=1;
        score.detail="记录症状";
        d.scores.add(score);
        return d;
    }
    @Test void checksCaseOwnershipBeforeValidatingMedia() {
        CaseRepository repo = mock(CaseRepository.class);
        CaseMediaService media = mock(CaseMediaService.class);
        User actor = new User(); actor.permissionId = 200;
        when(repo.require(actor.id, 7L, true)).thenThrow(new ApiException(404, "CASE_NOT_FOUND", "案例不存在"));
        CaseService service = new CaseService(repo, media, Validation.buildDefaultValidatorFactory().getValidator());
        assertEquals(404, assertThrows(ApiException.class, () -> service.save(actor, 7L, draft())).status);
        verifyNoInteractions(media);
    }
    @Test void scoreAndOwnershipValidation() {
        CaseRepository repo=mock(CaseRepository.class);
        Map<String,Object> dim=new HashMap<>();
        dim.put("name","问诊");
        when(repo.dimensions()).thenReturn(Collections.singletonList(dim));
        when(repo.bodyItems()).thenReturn(Collections.emptyList());
        CaseService service=new CaseService(repo,mock(CaseMediaService.class),Validation.buildDefaultValidatorFactory().getValidator());
        User u=new User();
        u.permissionId=100;
        CaseDraft d=draft();
        assertEquals(403,assertThrows(ApiException.class,()->service.validate(u,d)).status);
        u.permissionId=200;
        service.validate(u,d);
        d.scores.get(0).value="99.99";
        assertEquals(400,assertThrows(ApiException.class,()->service.validate(u,d)).status);
        d.scores.get(0).value="100";
        d.scores.get(0).stage=2;
        assertThrows(ApiException.class,()->service.validate(u,d));
        verify(repo,never()).save(anyLong(),any(),any());
    }
}
