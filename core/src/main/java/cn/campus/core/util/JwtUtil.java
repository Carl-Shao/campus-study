package cn.campus.core.util;

import cn.campus.core.common.dto.*;
import cn.campus.core.exception.*;
import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import java.time.Instant;
import java.util.Base64;

/**
 * JWT工具
 * @author Qi Shao
 * @date created in 2025/12/15
 *
 */
public final class JwtUtil {
    private final Algorithm algorithm;
    private final JWTVerifier verifier;

    private final RedisUtil redis;

    public JwtUtil(String base64Key, RedisUtil redis) {
        this.redis = redis;
        // 密钥要求 ≥32 字节 Base64；
        byte[] key = Base64.getDecoder().decode(base64Key);
        if (key.length < 32) throw new IllegalArgumentException("JWT_SECRET 需要至少 32 个随机字节的 Base64 编码");

        // 构建 HMAC256 算法
        algorithm = Algorithm.HMAC256(key);
        verifier =
                JWT.require(algorithm)
                        .withIssuer("campus-user")
                        .withAudience("campus-api")
                        .withClaimPresence("exp")
                        .withClaimPresence("sub")
                        .withClaimPresence("role")
                        .build();
    }

    // 签发 token
    public String issue(Identity user) {
        Instant now = Instant.now();
        return JWT.create()
                .withIssuer("campus-user")
                .withAudience("campus-api")
                // 随机 UUID
                .withJWTId(java.util.UUID.randomUUID().toString())
                // 用户 ID
                .withSubject(Long.toString(user.id()))
                // STUDENT 或 ADMIN
                .withClaim("role", user.role().name())
                .withIssuedAt(now)
                .withExpiresAt(now.plusSeconds(86400))
                .sign(algorithm);
    }

    // 校验 token
    public Identity verifyBearer(String bearer) {
        if (bearer == null || !bearer.startsWith("Bearer "))
            throw new BusinessException(Reason.UNAUTHENTICATED);
        try {
            var jwt = verifier.verify(bearer.substring(7));
            long id = Long.parseLong(jwt.getSubject());
            if (id <= 0) throw new IllegalArgumentException();
            // 查 Redis 黑名单
            if (redis.revoked(tokenId(jwt))) throw new BusinessException(Reason.UNAUTHENTICATED);
            return new Identity(id, Role.valueOf(jwt.getClaim("role").asString()));
        } catch (JWTVerificationException | IllegalArgumentException | NullPointerException ex) {
            throw new BusinessException(Reason.UNAUTHENTICATED);
        }
    }

    private String tokenId(com.auth0.jwt.interfaces.DecodedJWT jwt) {
        /*
        * 有 jti 用 jti
        * 没有 jti 用签名串
        */
        return jwt.getId() != null ? jwt.getId() : jwt.getSignature();
    }

    // 注销 token
    public void logout(String bearer) {
        // 确认 token 有效
        verifyBearer(bearer);
        var jwt = verifier.verify(bearer.substring(7));
        redis.revoke(
                tokenId(jwt), java.time.Duration.between(Instant.now(), jwt.getExpiresAtAsInstant()));
    }
}
