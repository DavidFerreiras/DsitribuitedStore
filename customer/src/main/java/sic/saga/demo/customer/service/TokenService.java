package sic.saga.demo.customer.service;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import sic.saga.demo.customer.entity.Customer;
import sic.saga.demo.customer.exception.ApiException;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * Signed tokens (JWT) that identify a customer. The order service checks them by
 * itself with the same secret, so it doesn't depend on this service to take orders.
 */
@Component
public class TokenService {

    public static final String ISSUER = "customer-service";

    private final SecretKey key;
    private final long minutes;

    public TokenService(@Value("${app.jwt.secret}") String secret, @Value("${app.jwt.minutes}") long minutes) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)); // refuses less than 32 bytes
        this.minutes = minutes;
    }

    public Instant expiration() {
        return Instant.now().plusSeconds(minutes * 60);
    }

    public String issue(Customer customer, Instant expiration) {
        return Jwts.builder()
                .setIssuer(ISSUER)
                .setSubject(customer.getId().toString())
                .setExpiration(Date.from(expiration))
                .signWith(key)
                .compact();
    }

    /** The customer identified by an Authorization header. */
    public UUID verify(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw unauthorized();
        }
        try {
            return UUID.fromString(Jwts.parserBuilder().setSigningKey(key).requireIssuer(ISSUER).build()
                    .parseClaimsJws(authorization.substring(7)).getBody().getSubject());
        } catch (JwtException | IllegalArgumentException e) {
            throw unauthorized();
        }
    }

    private static ApiException unauthorized() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Sign in first");
    }
}
