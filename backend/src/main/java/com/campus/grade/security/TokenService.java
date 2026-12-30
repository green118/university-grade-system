package com.campus.grade.security;

import com.campus.grade.domain.Role;
import com.campus.grade.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Optional;

/**
 * 轻量级 HMAC-SHA256 访问令牌。
 * 令牌结构：base64url(userId:role:issuedAtEpoch:expiresAtEpoch).base64url(HMAC-SHA256(payload))。
 * 该实现不依赖第三方 JWT 库，服务端每次请求都会重新校验账号启用状态与角色。
 */
@Service
public class TokenService {

    public record IssuedToken(String token, LocalDateTime expiresAt) {
    }

    public record TokenPayload(Long userId, Role role, long expiresAtEpoch) {
    }

    private final byte[] secret;
    private final long ttlSeconds;

    public TokenService(@Value("${app.security.token-secret}") String secret,
                        @Value("${app.security.token-ttl-minutes:480}") long ttlMinutes) {
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        if (this.secret.length < 32) {
            throw new IllegalArgumentException("APP_TOKEN_SECRET 至少需要 32 个字节");
        }
        if (ttlMinutes <= 0) {
            throw new IllegalArgumentException("令牌有效期必须大于 0 分钟");
        }
        this.ttlSeconds = ttlMinutes * 60;
    }

    public IssuedToken issue(UserRepository.UserAccount account) {
        Instant now = Instant.now();
        long expiresEpoch = now.plusSeconds(ttlSeconds).getEpochSecond();
        String payload = account.id() + ":" + account.role().name() + ":" + now.getEpochSecond() + ":" + expiresEpoch;
        String encodedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        String token = encodedPayload + "." + sign(encodedPayload);
        LocalDateTime expiresAt = LocalDateTime.ofInstant(Instant.ofEpochSecond(expiresEpoch), ZoneId.systemDefault());
        return new IssuedToken(token, expiresAt);
    }

    public Optional<TokenPayload> parse(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        int dot = token.lastIndexOf('.');
        if (dot <= 0 || dot == token.length() - 1) {
            return Optional.empty();
        }
        String encodedPayload = token.substring(0, dot);
        String signature = token.substring(dot + 1);
        String expected = sign(encodedPayload);
        if (!MessageDigest.isEqual(signature.getBytes(StandardCharsets.UTF_8),
                expected.getBytes(StandardCharsets.UTF_8))) {
            return Optional.empty();
        }
        try {
            String payload = new String(Base64.getUrlDecoder().decode(encodedPayload), StandardCharsets.UTF_8);
            String[] parts = payload.split(":", -1);
            if (parts.length != 4) {
                return Optional.empty();
            }
            long userId = Long.parseLong(parts[0]);
            Role role = Role.valueOf(parts[1]);
            long expiresEpoch = Long.parseLong(parts[3]);
            if (expiresEpoch <= Instant.now().getEpochSecond()) {
                return Optional.empty();
            }
            return Optional.of(new TokenPayload(userId, role, expiresEpoch));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            byte[] signature = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(signature);
        } catch (Exception ex) {
            throw new IllegalStateException("访问令牌签名失败", ex);
        }
    }
}
