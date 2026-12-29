package com.trippilot.auth.service;

import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
	
	private final JwtEncoder jwtEncoder;

    @Value("${jwt.expiration}")
    private long jwtExpiration;

    public JwtService(JwtEncoder jwtEncoder) {
        this.jwtEncoder = jwtEncoder;
    }

    /** The login that a token belongs to, or -1 */
    public static Long sessionId(Jwt jwt) {
        return jwt.getClaim("sid") instanceof Number id ? id.longValue() : -1L;
    }

    /** @param sessionId the login that this token belongs to */
    public String generateToken(Long userId, String email, String role, Long sessionId) {

        Instant now = Instant.now();
        Instant expiry = now.plusMillis(jwtExpiration);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("trippilot")
                .issuedAt(now)
                .expiresAt(expiry)
                .subject(email)
                .claim("userId", userId)
                .claim("role", role)
                .claim("sid", sessionId)
                .build();

        JwsHeader header = JwsHeader.with(org.springframework.security.oauth2.jose.jws.MacAlgorithm.HS256)
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }
}
