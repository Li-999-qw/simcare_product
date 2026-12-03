package com.simcare.backend.modules.cases.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.simcare.backend.platform.web.ApiException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/** Tencent Cloud TextToVoice API 2019-08-23; credentials never leave the server. */
@Component
public class TencentSpeechClient {
    private static final Logger LOG = LoggerFactory.getLogger(TencentSpeechClient.class);
    private static final String HOST = "tts.tencentcloudapi.com";
    private final Environment config;
    private final ObjectMapper json;
    private final RestTemplate http;

    public TencentSpeechClient(Environment config, ObjectMapper json) {
        this.config = config;
        this.json = json;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(20000);
        this.http = new RestTemplate(factory);
    }

    public String synthesize(String text, boolean female) {
        String id = config.getProperty("simcare.tencent-tts.secret-id", "");
        String key = config.getProperty("simcare.tencent-tts.secret-key", "");
        if (id.trim().isEmpty() || key.trim().isEmpty())
            throw new ApiException(503, "SPEECH_CONFIG", "语音服务尚未配置");
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("Text", text);
            body.put("SessionId", UUID.randomUUID().toString());
            body.put("VoiceType", config.getProperty("simcare.tencent-tts." + (female ? "female-voice" : "male-voice"), Integer.class, female ? 501004 : 501005));
            body.put("Codec", "mp3");
            body.put("SampleRate", 16000);
            body.put("Speed", 0);
            String payload = json.writeValueAsString(body);
            long timestamp = Instant.now().getEpochSecond();
            HttpHeaders headers = new HttpHeaders();
            headers.set("Content-Type", "application/json; charset=utf-8");
            headers.set("X-TC-Action", "TextToVoice");
            headers.set("X-TC-Version", "2019-08-23");
            headers.set("X-TC-Timestamp", String.valueOf(timestamp));
            headers.set("Authorization", authorization(id, key, payload, timestamp));
            String response = http.postForObject("https://" + HOST, new HttpEntity<>(payload, headers), String.class);
            JsonNode result = json.readTree(response).path("Response");
            if (result.has("Error")) {
                String code = result.path("Error").path("Code").asText();
                LOG.warn("Tencent TTS failed: code={}, requestId={}", code, result.path("RequestId").asText());
                if ("UnsupportedOperation.PkgExhausted".equals(code))
                    throw new ApiException(503, "SPEECH_QUOTA", "腾讯云语音额度不足，请联系管理员；文字问诊不受影响");
                throw new ApiException(502, "SPEECH_FAILED", "语音生成失败，可点击语音条重试");
            }
            String audio = result.path("Audio").asText("");
            if (audio.isEmpty() || audio.length() > 4000000) throw new IllegalStateException("Invalid audio");
            Base64.getDecoder().decode(audio);
            return audio;
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            // Do not log request headers, text, credentials, or provider response bodies.
            LOG.warn("Tencent TTS transport/response failure: {}", e.getClass().getSimpleName());
            throw new ApiException(502, "SPEECH_FAILED", "语音暂时不可用，可点击语音条重试");
        }
    }

    static String authorization(String id, String key, String payload, long timestamp) throws Exception {
        return authorization(id,key,payload,timestamp,"tts",HOST);
    }
    static String authorization(String id,String key,String payload,long timestamp,String service,String host)throws Exception {
        String date = Instant.ofEpochSecond(timestamp).atOffset(ZoneOffset.UTC).toLocalDate().toString();
        String scope = date + "/"+service+"/tc3_request";
        String canonical = "POST\n/\n\ncontent-type:application/json; charset=utf-8\nhost:" + host
            + "\n\ncontent-type;host\n" + sha256(payload);
        String toSign = "TC3-HMAC-SHA256\n" + timestamp + "\n" + scope + "\n" + sha256(canonical);
        byte[] dateKey = hmac(("TC3" + key).getBytes(StandardCharsets.UTF_8), date);
        byte[] serviceKey = hmac(dateKey, service);
        byte[] signingKey = hmac(serviceKey, "tc3_request");
        return "TC3-HMAC-SHA256 Credential=" + id + "/" + scope
            + ", SignedHeaders=content-type;host, Signature=" + hex(hmac(signingKey, toSign));
    }
    private static byte[] hmac(byte[] key, String value) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
    }
    private static String sha256(String value) throws Exception {
        return hex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    }
    private static String hex(byte[] bytes) {
        StringBuilder result = new StringBuilder();
        for (byte b : bytes) result.append(String.format("%02x", b & 255));
        return result.toString();
    }
}
