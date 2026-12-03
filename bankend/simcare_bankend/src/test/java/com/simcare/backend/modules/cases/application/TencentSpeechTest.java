package com.simcare.backend.modules.cases.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.platform.web.ApiException;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class TencentSpeechTest {
    private TencentSpeechClient client() {
        return new TencentSpeechClient(new MockEnvironment()
            .withProperty("simcare.tencent-tts.secret-id", "test-id")
            .withProperty("simcare.tencent-tts.secret-key", "test-key"), new ObjectMapper());
    }
    @Test void sendsSignedRequestAndReturnsAudio() {
        TencentSpeechClient client = client();
        MockRestServiceServer server = MockRestServiceServer.createServer((RestTemplate) ReflectionTestUtils.getField(client,"http"));
        server.expect(requestTo("https://tts.tencentcloudapi.com"))
            .andExpect(header("X-TC-Version", "2019-08-23"))
            .andExpect(header("X-TC-Action", "TextToVoice"))
            .andExpect(jsonPath("$.VoiceType").value(501004))
            .andExpect(jsonPath("$.Text").value("医生您好"))
            .andRespond(withSuccess("{\"Response\":{\"Audio\":\"SUQz\"}}", MediaType.APPLICATION_JSON));
        assertEquals("SUQz", client.synthesize("医生您好", true));
        server.verify();
    }
    @Test void providerErrorsDoNotLeakSensitiveResponse() {
        TencentSpeechClient client = client();
        MockRestServiceServer server = MockRestServiceServer.createServer((RestTemplate) ReflectionTestUtils.getField(client,"http"));
        server.expect(requestTo("https://tts.tencentcloudapi.com"))
            .andRespond(withSuccess("{\"Response\":{\"Error\":{\"Code\":\"AuthFailure\",\"Message\":\"secret information\"}}}", MediaType.APPLICATION_JSON));
        ApiException error = assertThrows(ApiException.class, () -> client.synthesize("医生您好", false));
        assertFalse(error.getMessage().contains("secret information"));
    }
    @Test void rejectsUnauthorizedCaseBeforeCallingProvider() {
        CaseService cases = mock(CaseService.class);
        TencentSpeechClient client = mock(TencentSpeechClient.class);
        User user = new User();
        when(cases.detail(user, 3L)).thenThrow(new ApiException(403,"FORBIDDEN","无权访问"));
        PatientSpeechService service = new PatientSpeechService(cases, client, null, "test");
        PatientSpeechService.SpeechRequest request = new PatientSpeechService.SpeechRequest();
        request.text = "医生您好";
        assertThrows(ApiException.class, () -> service.speak(user,3L,request));
        verifyNoInteractions(client);
    }
    @Test
    @EnabledIfSystemProperty(named="simcare.tts.live", matches="true")
    void liveTencentSynthesis() throws Exception {
        MockEnvironment config = new MockEnvironment();
        try (java.io.InputStream input = java.nio.file.Files.newInputStream(java.nio.file.Paths.get("application.yml"))) {
            Map<?,?> root = new org.yaml.snakeyaml.Yaml().load(input);
            Map<?,?> tts = (Map<?,?>) ((Map<?,?>) root.get("simcare")).get("tencent-tts");
            config.setProperty("simcare.tencent-tts.secret-id", String.valueOf(tts.get("secret-id")));
            config.setProperty("simcare.tencent-tts.secret-key", String.valueOf(tts.get("secret-key")));
        }
        for (boolean female : new boolean[]{false, true}) {
            String audio = new TencentSpeechClient(config, new ObjectMapper()).synthesize("医生您好，我有些不舒服。", female);
            assertTrue(Base64.getDecoder().decode(audio).length > 1000);
            System.out.println("Tencent live synthesis " + (female ? "female" : "male") + " audio bytes: " + Base64.getDecoder().decode(audio).length);
        }
    }
}
