package cn.campus.core.util;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import cn.campus.core.common.dto.Identity;
import cn.campus.core.common.dto.Role;
import cn.campus.core.exception.BusinessException;
import cn.campus.core.exception.Reason;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class JwtUtilTest {
    private static final String SECRET =
            Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes());

    private RedisUtil redis;
    private JwtUtil jwtUtil;

    @BeforeEach
    public void setUp() {
        redis = mock(RedisUtil.class);
        when(redis.revoked(anyString())).thenReturn(false);
        jwtUtil = new JwtUtil(SECRET, redis);
    }

    @Test
    public void issueAndVerifyTest() {
        String token = jwtUtil.issue(new Identity(10L, Role.STUDENT));
        assertNotNull(token);
        Identity identity = jwtUtil.verifyBearer("Bearer " + token);
        assertEquals(10L, identity.id());
        assertEquals(Role.STUDENT, identity.role());
    }

    @Test
    public void verifyAdminRoleTest() {
        String token = jwtUtil.issue(new Identity(1L, Role.ADMIN));
        Identity identity = jwtUtil.verifyBearer("Bearer " + token);
        assertEquals(1L, identity.id());
        assertEquals(Role.ADMIN, identity.role());
    }

    @Test
    public void verifyBearerInvalidTest() {
        BusinessException ex =
                assertThrows(BusinessException.class, () -> jwtUtil.verifyBearer(null));
        assertEquals(Reason.UNAUTHENTICATED, ex.reason);

        ex = assertThrows(BusinessException.class, () -> jwtUtil.verifyBearer("token"));
        assertEquals(Reason.UNAUTHENTICATED, ex.reason);

        ex = assertThrows(BusinessException.class, () -> jwtUtil.verifyBearer("Bearer bad.token.value"));
        assertEquals(Reason.UNAUTHENTICATED, ex.reason);
    }

    @Test
    public void verifyRevokedTokenTest() {
        String token = jwtUtil.issue(new Identity(10L, Role.STUDENT));
        when(redis.revoked(anyString())).thenReturn(true);
        BusinessException ex =
                assertThrows(BusinessException.class, () -> jwtUtil.verifyBearer("Bearer " + token));
        assertEquals(Reason.UNAUTHENTICATED, ex.reason);
    }

    @Test
    public void logoutRevokesTokenTest() {
        String token = jwtUtil.issue(new Identity(10L, Role.STUDENT));
        jwtUtil.logout("Bearer " + token);
        verify(redis).revoke(anyString(), any(Duration.class));
    }

    @Test
    public void expiredTokenRejectedTest() {
        byte[] key = Base64.getDecoder().decode(SECRET);
        Instant past = Instant.now().minusSeconds(120);
        String expired = JWT.create()
                .withIssuer("campus-user")
                .withAudience("campus-api")
                .withJWTId("expired-id")
                .withSubject("10")
                .withClaim("role", "STUDENT")
                .withIssuedAt(past.minusSeconds(60))
                .withExpiresAt(past)
                .sign(Algorithm.HMAC256(key));
        BusinessException ex =
                assertThrows(BusinessException.class, () -> jwtUtil.verifyBearer("Bearer " + expired));
        assertEquals(Reason.UNAUTHENTICATED, ex.reason);
    }

    @Test
    public void shortSecretRejectedTest() {
        String shortSecret = Base64.getEncoder().encodeToString("too-short".getBytes());
        assertThrows(IllegalArgumentException.class, () -> new JwtUtil(shortSecret, redis));
    }
}
