package MbemX2.example.JobForMe.Security;




import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.List;

@Service
public class JwtService {

    private final JwtProperties jwtProperties;
    private final SecretKey signingKey;

    public JwtService(JwtProperties jwtProperties) {

        this.jwtProperties = jwtProperties;

        byte[] keyBytes = Decoders.BASE64.decode(
                jwtProperties.secret()
        );

        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    }

    /**
     * Generates a JWT token for an authenticated user.
     */
    public String generateToken(
            Long userId,
            String phoneNumber,
            Collection<String> roles) {

        Instant now = Instant.now();

        Instant expiration = now.plusMillis(
                jwtProperties.expirationMs()
        );

        return Jwts.builder()
                .subject(userId.toString())
                .claim("phoneNumber", phoneNumber)
                .claim("roles", roles)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiration))
                .signWith(signingKey)
                .compact();
    }

    /**
     * Extracts the user ID from a JWT token.
     */
    public Long extractUserId(String token) {

        String subject = extractAllClaims(token).getSubject();

        return Long.parseLong(subject);
    }

    /**
     * Extracts the phone number from a JWT token.
     */
    public String extractPhoneNumber(String token) {

        return extractAllClaims(token).get("phoneNumber", String.class);
    }

    /**
     * Extracts the user's roles from a JWT token.
     */
    public List<String> extractRoles(String token) {

        Claims claims = extractAllClaims(token);

        List<?> roles = claims.get("roles", List.class);

        if (roles == null) {
            return List.of();
        }

        return roles.stream()
                .map(Object::toString)
                .toList();
    }

    /**
     * Extracts the token expiration date.
     */
    public Date extractExpiration(String token) {

        return extractAllClaims(token).getExpiration();
    }

    /**
     * Checks whether the token is correctly signed
     * and has not expired.
     */
    public boolean isTokenValid(String token) {

        try {

            Claims claims = extractAllClaims(token);

            return claims.getExpiration() != null
                    && claims.getExpiration().after(new Date());

        } catch (JwtException | IllegalArgumentException exception) {

            return false;
        }
    }

    /**
     * Parses and verifies the JWT signature.
     */
    private Claims extractAllClaims(String token) {

        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
