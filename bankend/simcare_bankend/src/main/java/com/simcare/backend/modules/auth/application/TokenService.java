package com.simcare.backend.modules.auth.application;
import com.simcare.backend.platform.web.ApiException;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import java.util.*;
import java.time.Duration;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
@Service
public class TokenService {
    private final SecretKey key;
    private final StringRedisTemplate redis;
    private final String prefix;
    public final long ttl;
    public TokenService(StringRedisTemplate redis, @Value("${simcare.jwt-secret}") String secret,
                        @Value("${simcare.redis-prefix}") String prefix,
                        @Value("${simcare.session-seconds}") long ttl) {
        this.redis = redis;
        this.prefix = prefix;
        this.ttl = ttl;
        byte[] decoded = Base64.getDecoder().decode(secret);
        if (decoded.length != 32) throw new IllegalArgumentException("JWT key must be 32 random bytes");
        this.key = Keys.hmacShaKeyFor(decoded);
    }
    public String issue(long userId) {
        String id = UUID.randomUUID().toString();
        Date now = new Date();
        String token = Jwts.builder().issuer("simcare").subject(Long.toString(userId)).id(id)
            .issuedAt(now).expiration(new Date(now.getTime() + ttl * 1000))
            .signWith(key, Jwts.SIG.HS256).compact();
        redis.opsForValue().set(prefix + ":session:" + id, Long.toString(userId), Duration.ofSeconds(ttl));
        return token;
    }
    public Claims verify(String header) {
        if (header == null || !header.startsWith("Bearer ") || header.length() > 2048) throw denied();
        try {
            Jws<Claims> signed = Jwts.parser().verifyWith(key).requireIssuer("simcare").build()
                .parseSignedClaims(header.substring(7));
            Claims claims = signed.getPayload();
            if (!"HS256".equals(signed.getHeader().getAlgorithm()) || claims.getExpiration() == null
                    || claims.getId() == null || claims.getSubject() == null) throw denied();
            Long.parseLong(claims.getSubject());
            String stored = redis.opsForValue().get(prefix + ":session:" + claims.getId());
            if (!claims.getSubject().equals(stored)) throw denied();
            return claims;
        } catch (JwtException | IllegalArgumentException error) {
            throw denied();
        }
    }
    public void revoke(Claims claims) { redis.delete(prefix + ":session:" + claims.getId()); }
    public static ApiException denied() { return new ApiException(401, "UNAUTHENTICATED", "请重新登录"); }
}
