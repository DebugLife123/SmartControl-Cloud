package com.smartcontrol.cloud;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.Duration;
import java.util.Date;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
class Tokens {
    private final SecretKey key;
    Tokens(@Value("${smartcontrol.jwt-secret}") String secret) {
        key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }
    String issue(String username) {
        Instant now = Instant.now();
        return Jwts.builder().issuer("smartcontrol").subject(username).issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(Duration.ofHours(2)))).signWith(key).compact();
    }
    String verify(String token) {
        return Jwts.parser().verifyWith(key).requireIssuer("smartcontrol").build()
                .parseSignedClaims(token).getPayload().getSubject();
    }
}
