package com.simcare.backend.modules.cases.application;
import com.fasterxml.jackson.databind.*;
import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.platform.web.ApiException;
import java.util.*;
import java.util.concurrent.Semaphore;
import java.time.Instant;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
@Service
public class SpeechRecognitionService {
 private final Environment config;private final ObjectMapper json;private final StringRedisTemplate redis;private final Semaphore capacity=new Semaphore(4);
 private static final DefaultRedisScript<Long> LIMIT=new DefaultRedisScript<>("local n=redis.call('INCR',KEYS[1]); if n==1 then redis.call('EXPIRE',KEYS[1],60) end; return n",Long.class);
 public SpeechRecognitionService(Environment config,ObjectMapper json,StringRedisTemplate redis){this.config=config;this.json=json;this.redis=redis;}
 public String recognize(User actor,String data){
  if(actor==null||actor.deleted||(actor.permissionId!=100&&actor.permissionId!=200))throw new ApiException(403,"SPEECH_ROLE","仅学生及教师可使用语音输入");
  byte[] audio=validate(data);
  Long count=redis.execute(LIMIT,Collections.singletonList(config.getProperty("simcare.redis-prefix","simcare")+":asr:"+actor.id));
  if(count==null||count>20||!capacity.tryAcquire())throw new ApiException(429,"ASR_BUSY","语音识别繁忙，请稍后重试");
  try{
   String id=config.getProperty("simcare.tencent-asr.secret-id",config.getProperty("simcare.tencent-tts.secret-id",""));String key=config.getProperty("simcare.tencent-asr.secret-key",config.getProperty("simcare.tencent-tts.secret-key",""));
   if(id.trim().isEmpty()||key.trim().isEmpty())throw new ApiException(503,"ASR_CONFIG","请配置腾讯云语音识别服务");
   Map<String,Object> body=new LinkedHashMap<>();body.put("EngSerViceType",config.getProperty("simcare.tencent-asr.engine","16k_zh"));body.put("SourceType",1);body.put("VoiceFormat","wav");body.put("Data",data);body.put("DataLen",audio.length);body.put("UsrAudioKey",UUID.randomUUID().toString());
   String payload=json.writeValueAsString(body);long timestamp=Instant.now().getEpochSecond();HttpHeaders headers=new HttpHeaders();headers.set("Content-Type","application/json; charset=utf-8");headers.set("X-TC-Action","SentenceRecognition");headers.set("X-TC-Version","2019-06-14");headers.set("X-TC-Region","ap-shanghai");headers.set("X-TC-Timestamp",String.valueOf(timestamp));headers.set("Authorization",TencentSpeechClient.authorization(id,key,payload,timestamp,"asr","asr.tencentcloudapi.com"));
   SimpleClientHttpRequestFactory factory=new SimpleClientHttpRequestFactory();factory.setConnectTimeout(5000);factory.setReadTimeout(30000);
   JsonNode result=json.readTree(new RestTemplate(factory).postForObject("https://asr.tencentcloudapi.com",new HttpEntity<>(payload,headers),String.class)).path("Response");
   if(result.has("Error"))throw new ApiException(502,"ASR_PROVIDER","语音识别失败，请检查腾讯云 ASR 是否已开通、权限及额度是否正常");
   String text=result.path("Result").asText("").trim();if(text.isEmpty())throw new ApiException(422,"ASR_EMPTY","未识别到清晰语音，请重试");return text;
  }catch(ApiException e){throw e;}catch(Exception e){throw new ApiException(502,"ASR_FAILED","语音识别暂时不可用，请稍后重试");}finally{capacity.release();}
 }
 static byte[] validate(String data){try{byte[] b=Base64.getDecoder().decode(data);java.nio.ByteBuffer v=java.nio.ByteBuffer.wrap(b).order(java.nio.ByteOrder.LITTLE_ENDIAN);if(b.length<3244||b.length>1760044||v.getInt(0)!=0x46464952||v.getInt(8)!=0x45564157||v.getInt(12)!=0x20746d66||v.getInt(16)!=16||v.getShort(20)!=1||v.getShort(22)!=1||v.getInt(24)!=16000||v.getShort(34)!=16||v.getInt(36)!=0x61746164||v.getInt(40)!=b.length-44)throw new IllegalArgumentException();return b;}catch(Exception e){throw new ApiException(400,"ASR_AUDIO","请录制有效语音，每次最长55秒");}}
}
