package com.simcare.backend;
import com.simcare.backend.modules.cases.dto.ReportDraft;
import com.simcare.backend.modules.cases.application.ReportFiles;
import com.simcare.backend.modules.cases.dto.FileRequest;
import org.junit.jupiter.api.Test;
import javax.validation.Validation;
import static org.junit.jupiter.api.Assertions.*;
class ReportTest {
 @Test void invalidReportAndNestedRowsAreRejected() {
  ReportDraft r=new ReportDraft();r.kind="test";r.title="血常规";r.subtitle="血常规";
  r.rows.add(new ReportDraft.Item());
  assertFalse(Validation.buildDefaultValidatorFactory().getValidator().validate(r).isEmpty());
  r.rows.get(0).name="白细胞";
  assertTrue(Validation.buildDefaultValidatorFactory().getValidator().validate(r).isEmpty());
  r.kind="other";
  assertFalse(Validation.buildDefaultValidatorFactory().getValidator().validate(r).isEmpty());
 }
 @Test void uploadsRejectDisguisedFilesAndForeignPaths() {
  ReportFiles f=new ReportFiles(); FileRequest request=new FileRequest();
  request.name="fake.dcm";request.content=java.util.Base64.getEncoder().encodeToString("<script>bad</script>".getBytes());
  assertThrows(RuntimeException.class,()->f.save(1,request));
  assertThrows(RuntimeException.class,()->f.validate(1,"../../application-local.properties"));
  assertThrows(RuntimeException.class,()->f.validate(1,"2_00000000-0000-0000-0000-000000000000.png"));
 }
}
