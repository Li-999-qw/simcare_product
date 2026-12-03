package com.simcare.backend.modules.cases.application;

import com.simcare.backend.modules.auth.entity.User;
import com.simcare.backend.modules.cases.dto.CaseDraft;
import com.simcare.backend.platform.web.ApiException;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.Semaphore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

@Service
public class PatientSpeechService {
    private final CaseService cases;
    private final TencentSpeechClient client;
    private final StringRedisTemplate redis;
    private final String prefix;
    private final Semaphore capacity = new Semaphore(8);
    private static final DefaultRedisScript<Long> LIMIT = new DefaultRedisScript<>(
        "local n=redis.call('INCR',KEYS[1]); if n==1 then redis.call('EXPIRE',KEYS[1],60) end; return n", Long.class);
    public PatientSpeechService(CaseService cases, TencentSpeechClient client, StringRedisTemplate redis,
                               @Value("${simcare.redis-prefix}") String prefix) {
        this.cases=cases; this.client=client; this.redis=redis; this.prefix=prefix;
    }
    public Map<String, String> speak(User actor, long caseId, SpeechRequest request) {
        return speak(actor,request,cases.detail(actor,caseId));
    }
    public Map<String, String> speak(User actor, SpeechRequest request, CaseDraft draft) {
        Long count = redis.execute(LIMIT, Collections.singletonList(prefix + ":speech:" + actor.id));
        if (count == null || count > 60 || !capacity.tryAcquire())
            throw new ApiException(429, "SPEECH_BUSY", "语音服务繁忙，请稍后重试");
        try {
            return Collections.singletonMap("audio", client.synthesize(request.text.trim(), Integer.valueOf(2).equals(draft.patient.gender)));
        } finally { capacity.release(); }
    }
    public static class SpeechRequest {
        @javax.validation.constraints.NotBlank
        @javax.validation.constraints.Size(max=120)
        public String text;
    }
}
