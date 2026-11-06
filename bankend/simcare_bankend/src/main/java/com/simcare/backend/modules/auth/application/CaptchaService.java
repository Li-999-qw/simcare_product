package com.simcare.backend.modules.auth.application;
import com.simcare.backend.platform.web.ApiException;
import com.google.code.kaptcha.Producer;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.Duration;
import java.util.*;
import javax.imageio.ImageIO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
@Service
public class CaptchaService {
    private final StringRedisTemplate redis;
    private final Producer captchaProducer;
    private final String prefix;
    private final long ttl;
    private final int captchaLimit;
    private final int attemptLimit;
    private static final DefaultRedisScript<String> CONSUME = new DefaultRedisScript<>(
        "local v=redis.call('GET',KEYS[1]); redis.call('DEL',KEYS[1]); return v", String.class);
    private static final DefaultRedisScript<Long> LIMIT = new DefaultRedisScript<>(
        "local n=redis.call('INCR',KEYS[1]); if n==1 then redis.call('EXPIRE',KEYS[1],ARGV[1]) end; return n", Long.class);
    public CaptchaService(StringRedisTemplate redis, Producer captchaProducer, @Value("${simcare.redis-prefix}") String prefix,
                          @Value("${simcare.captcha-seconds}") long ttl,
                          @Value("${simcare.captcha-per-minute}") int captchaLimit,
                          @Value("${simcare.attempts-per-minute}") int attemptLimit) {
        this.redis = redis;
        this.captchaProducer = captchaProducer;
        this.prefix = prefix;
        this.ttl = ttl;
        this.captchaLimit = captchaLimit;
        this.attemptLimit = attemptLimit;
    }
    public void limit(String operation, String address) {
        int maximum = "captcha".equals(operation) ? captchaLimit : attemptLimit;
        Long count = redis.execute(LIMIT, Collections.singletonList(prefix + ":rate-limit:" + operation + ":" + address), "60");
        if (count == null || count > maximum) {
            throw new ApiException(429, "TOO_MANY_REQUESTS", "操作频繁，请稍后重试");
        }
    }
    public Map<String, Object> create() {
        String code = captchaProducer.createText();
        String id = UUID.randomUUID().toString().replace("-", "");
        BufferedImage image = captchaProducer.createImage(code);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", out);
            redis.opsForValue().set(prefix + ":captcha:" + id, code, Duration.ofSeconds(ttl));
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("captchaId", id);
            result.put("image", "data:image/png;base64," + Base64.getEncoder().encodeToString(out.toByteArray()));
            result.put("expiresIn", ttl);
            return result;
        } catch (java.io.IOException error) {
            throw new ApiException(500, "CAPTCHA_FAILED", "验证码生成失败");
        }
    }
    public void verify(String id, String code) {
        String expected = redis.execute(CONSUME, Collections.singletonList(prefix + ":captcha:" + id));
        if (expected == null || !expected.equals(code)) {
            throw new ApiException(400, "INVALID_CAPTCHA", "验证码错误或已过期，请重新输入");
        }
    }
}
