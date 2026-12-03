package com.simcare.backend.modules.cases.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.simcare.backend.platform.web.ApiException;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.dto.LabGenerationRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.web.client.RestTemplate;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.http.*;
import java.io.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class LabGenerationServiceTest {
    private com.simcare.backend.platform.ai.ModelConfiguration.Profile profile(String key) {
        return new com.simcare.backend.platform.ai.ModelConfiguration.Profile(new MockEnvironment().withProperty("simcare.qwen.api-key",key),"bailian");
    }
    @Test void clinicalContextIsStructuredAndIncludesZeroAge() throws Exception {
        LabGenerationRequest request=new LabGenerationRequest();
        request.description="突出异常指标";request.gender=2;request.age=0;
        request.diagnosis="教学诊断";request.keywords="案例关键词";request.reportName="血常规";
        com.fasterxml.jackson.databind.JsonNode context=json.readTree(service.contextPrompt(request));
        assertEquals("女",context.path("患者性别").asText());
        assertEquals(0,context.path("患者年龄（岁）").asInt());
        assertEquals(request.diagnosis,context.path("案例诊断名称").asText());
        assertEquals(request.keywords,context.path("案例关键词").asText());
        assertEquals("血常规",context.path("检验报告名称").asText());
        assertTrue(LabGenerationService.PROMPT.contains("禁止只列异常值"));
    }
    private final ObjectMapper json=new ObjectMapper();
    private final MockEnvironment config=new MockEnvironment();
    private final LabGenerationService service=new LabGenerationService(config,json);
    private String envelope(String content,String finish) throws Exception {
        Map<String,Object> choice=new HashMap<>();choice.put("finish_reason",finish);choice.put("message",Collections.singletonMap("content",content));
        return json.writeValueAsString(Collections.singletonMap("choices",Collections.singletonList(choice)));
    }
    private String rows() { return "{\"rows\":[{\"name\":\"白细胞\",\"code\":\"WBC\",\"result\":\"8.0\",\"unit\":\"10^9/L\",\"reference\":\"3.5-9.5\",\"id\":\"untrusted\"}]}"; }
    @Test void acceptsOnlyValidatedEditableFields() throws Exception {
        assertEquals("WBC",service.parse(envelope(rows(),"stop")).get(0).code);
        assertNull(service.parse(envelope(rows(),"stop")).get(0).id);
        for(String invalid:Arrays.asList("not json","{\"rows\":[{\"name\":\"白细胞\"}]}",rows().replace("\"8.0\"","8.0")))
            assertEquals("AI_INVALID_RESULT",assertThrows(ApiException.class,()->service.parse(envelope(invalid,"stop"))).code);
        assertThrows(ApiException.class,()->service.parse(envelope(rows(),"length")));
    }
    @Test void providerErrorsDoNotExposeCredentialsOrRawBodies() {
        RestTemplate client=new RestTemplate();MockRestServiceServer server=MockRestServiceServer.bindTo(client).build();
        server.expect(anything()).andRespond(withStatus(HttpStatus.UNAUTHORIZED).body("secret-provider-detail"));
        ApiException error=assertThrows(ApiException.class,()->service.call(client,profile("secret-key"),"血常规"));
        assertEquals("AI_AUTH_FAILED",error.code);assertFalse(error.getMessage().contains("secret"));server.verify();
    }
    @Test void recordsRawResponseBeforeParsingEvenWhenMalformed() throws Exception {
        for(String content:Arrays.asList(rows(),"invalid-json")) {
            String response=envelope(content,"stop");
            RestTemplate client=new RestTemplate();MockRestServiceServer server=MockRestServiceServer.bindTo(client).build();
            server.expect(anything()).andRespond(withSuccess(response,MediaType.APPLICATION_JSON));
            java.util.concurrent.atomic.AtomicReference<String> recorded=new java.util.concurrent.atomic.AtomicReference<>();
            if(content.equals("invalid-json")) assertThrows(ApiException.class,()->service.call(client,profile("fixture-key"),"检验",recorded::set));
            else assertEquals(1,service.call(client,profile("fixture-key"),"检验",recorded::set).size());
            assertEquals(response,recorded.get());server.verify();
        }
    }
    @Test void readsResponseBodyOnceEvenWhenClientReplaysBufferedStreams() throws Exception {
        RestTemplate client=new RestTemplate();MockRestServiceServer server=MockRestServiceServer.bindTo(client).build();
        byte[] payload=envelope(rows(),"stop").getBytes(java.nio.charset.StandardCharsets.UTF_8);
        java.util.concurrent.atomic.AtomicInteger reads=new java.util.concurrent.atomic.AtomicInteger();
        server.expect(anything()).andRespond(request->new org.springframework.mock.http.client.MockClientHttpResponse(payload,HttpStatus.OK){
            @Override public InputStream getBody(){reads.incrementAndGet();return new ByteArrayInputStream(payload);}
        });
        assertEquals(1,service.call(client,profile("fixture-key"),"肝功能").size());
        // MockClientHttpResponse.close() also obtains the stream to close it.
        assertEquals(2,reads.get());server.verify();
    }
    @Test void distinguishesEmptyTruncatedAndDuplicateOutput() throws Exception {
        assertEquals("AI_EMPTY_RESULT",assertThrows(ApiException.class,()->service.parse(envelope("{\"rows\":[]}","stop"))).code);
        assertEquals("AI_TRUNCATED",assertThrows(ApiException.class,()->service.parse(envelope(rows(),"length"))).code);
        com.fasterxml.jackson.databind.JsonNode row=json.readTree(rows()).path("rows").get(0);
        String duplicate=json.writeValueAsString(Collections.singletonMap("rows",Arrays.asList(row,row)));
        assertEquals("AI_DUPLICATE_ITEMS",assertThrows(ApiException.class,()->service.parse(envelope(duplicate,"stop"))).code);
    }
    @Test void requestsStructuredNonThinkingJsonAndReturnsRows() throws Exception {
        RestTemplate client=new RestTemplate();MockRestServiceServer server=MockRestServiceServer.bindTo(client).build();
        server.expect(anything()).andExpect(method(HttpMethod.POST)).andExpect(header("Authorization","Bearer fixture-key"))
            .andExpect(content().string(org.hamcrest.Matchers.containsString("json_object")))
            .andRespond(withSuccess(envelope(rows(),"stop"),MediaType.APPLICATION_JSON));
        assertEquals(1,service.call(client,profile("fixture-key"),"生成血常规教学数据").size());server.verify();
    }
    @Test void enforcesRoleAndConfigurationBeforeCallingProvider() {
        User student=new User();student.permissionId=100;
        assertEquals(403,assertThrows(ApiException.class,()->service.generate(student,"血常规")).status);
        User teacher=new User();teacher.permissionId=200;
        assertEquals("AI_NOT_CONFIGURED",assertThrows(ApiException.class,()->service.generate(teacher,"血常规")).code);
        assertEquals(400,assertThrows(ApiException.class,()->service.generate(teacher," ")).status);
    }
    @Test @EnabledIfSystemProperty(named="qwen.live",matches="true")
    void liveLiverPanelGeneration() throws Exception {
        Properties local=new Properties();try(InputStream in=new FileInputStream("application-local.properties")){local.load(in);}
        LabGenerationRequest request=new LabGenerationRequest();request.description="生成肝癌晚期的肝功能检查报告";
        request.gender=1;request.age=60;request.diagnosis="肝癌晚期";request.keywords="肝癌晚期";request.reportName="检验报告单";
        config.setProperty("simcare.qwen.api-key",local.getProperty("SIMCARE_QWEN_API_KEY"));
        User teacher=new User();teacher.id=1;teacher.permissionId=200;
        assertFalse(service.generate(teacher,request).isEmpty());
        org.springframework.http.client.SimpleClientHttpRequestFactory factory=new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);factory.setReadTimeout(45000);
        RestTemplate client=new RestTemplate(new org.springframework.http.client.BufferingClientHttpRequestFactory(factory));
        client.getInterceptors().add((http,body,execution)->{
            org.springframework.http.client.ClientHttpResponse response=execution.execute(http,body);
            byte[] bytes=org.springframework.util.StreamUtils.copyToByteArray(response.getBody());
            java.nio.file.Files.write(java.nio.file.Paths.get("target/lab-reproduction.json"),bytes);
            return response;
        });
        assertFalse(service.call(client,profile(local.getProperty("SIMCARE_QWEN_API_KEY")),service.contextPrompt(request)).isEmpty());
    }
    @Test @EnabledIfSystemProperty(named="qwen.live",matches="true")
    void liveSyntheticGeneration() throws Exception {
        Properties local=new Properties();try(InputStream in=new FileInputStream("application-local.properties")){local.load(in);}
        config.setProperty("simcare.qwen.api-key",local.getProperty("SIMCARE_QWEN_API_KEY"));
        User teacher=new User();teacher.id=1;teacher.permissionId=200;
        LabGenerationRequest request=new LabGenerationRequest();request.description="生成血常规，重点体现异常指标";
        request.gender=1;request.age=45;request.diagnosis="肺炎";request.keywords="细菌感染,发热";request.reportName="血常规";
        assertTrue(service.generate(teacher,request).size()>=20,"血常规应包含完整常规项目，而非仅有异常指标");
    }
}
