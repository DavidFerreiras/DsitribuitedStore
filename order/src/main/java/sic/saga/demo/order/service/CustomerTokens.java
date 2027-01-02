package sic.saga.demo.order.service;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Checks the tokens issued by the customer service, with the secret that both
 * share. No call is made, so orders don't depend on that service being up.
 */
@Component
public class CustomerTokens {

    private static final String ISSUER = "customer-service";

    private final SecretKey key;

    public CustomerTokens(@Value("${app.jwt.secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /** The customer identified by an Authorization header. */
    public UUID customer(String authorization) {
        if (authorization != null && authorization.startsWith("Bearer ")) {
            try {
                return UUID.fromString(Jwts.parserBuilder().setSigningKey(key).requireIssuer(ISSUER).build()
                        .parseClaimsJws(authorization.substring(7)).getBody().getSubject());
            } catch (JwtException | IllegalArgumentException e) {
                // answered below
            }
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in first");
    }
}
