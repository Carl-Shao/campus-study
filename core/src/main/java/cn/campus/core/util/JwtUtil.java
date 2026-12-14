package cn.campus.core.util;

import cn.campus.core.common.dto.*;
import cn.campus.core.exception.*;
import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import java.time.Instant;
import java.util.Base64;

public final class JwtUtil {
  private final Algorithm algorithm;
  private final JWTVerifier verifier;

  public JwtUtil(String base64Key) {
    byte[] key = Base64.getDecoder().decode(base64Key);
    if (key.length < 32) throw new IllegalArgumentException("JWT_SECRET 需要至少 32 个随机字节的 Base64 编码");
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

  public String issue(Identity user) {
    Instant now = Instant.now();
    return JWT.create()
        .withIssuer("campus-user")
        .withAudience("campus-api")
        .withSubject(Long.toString(user.id()))
        .withClaim("role", user.role().name())
        .withIssuedAt(now)
        .withExpiresAt(now.plusSeconds(86400))
        .sign(algorithm);
  }

  public Identity verifyBearer(String bearer) {
    if (bearer == null || !bearer.startsWith("Bearer "))
      throw new BusinessException(Reason.UNAUTHENTICATED);
    try {
      var jwt = verifier.verify(bearer.substring(7));
      long id = Long.parseLong(jwt.getSubject());
      if (id <= 0) throw new IllegalArgumentException();
      return new Identity(id, Role.valueOf(jwt.getClaim("role").asString()));
    } catch (JWTVerificationException | IllegalArgumentException | NullPointerException ex) {
      throw new BusinessException(Reason.UNAUTHENTICATED);
    }
  }
}
