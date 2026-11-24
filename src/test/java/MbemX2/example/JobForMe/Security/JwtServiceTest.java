package MbemX2.example.JobForMe.Security;




import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Encoders;
import io.jsonwebtoken.security.Keys;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;

    private static final String SECRET =
            Encoders.BASE64.encode(
                    new byte[32]
            );

    private static final long EXPIRATION_MS =
            3600000L;

    @BeforeEach
    void setUp() {

        JwtProperties properties =
                new JwtProperties(
                        SECRET,
                        EXPIRATION_MS
                );

        jwtService = new JwtService(properties);
    }

    @Test
    void shouldGenerateValidToken() {

        String token = jwtService.generateToken(
                1L,
                "+237690123456",
                List.of("ROLE_CUSTOMER")
        );

        assertNotNull(token);
        assertFalse(token.isBlank());
        assertTrue(jwtService.isTokenValid(token));
    }

    @Test
    void shouldExtractUserId() {

        String token = jwtService.generateToken(
                15L,
                "+237690123456",
                List.of("ROLE_CUSTOMER")
        );

        assertEquals(
                15L,
                jwtService.extractUserId(token)
        );
    }

    @Test
    void shouldExtractPhoneNumber() {

        String token = jwtService.generateToken(
                1L,
                "+237690123456",
                List.of("ROLE_CUSTOMER")
        );

        assertEquals(
                "+237690123456",
                jwtService.extractPhoneNumber(token)
        );
    }

    @Test
    void shouldExtractRoles() {

        List<String> roles = List.of(
                "ROLE_CUSTOMER",
                "ROLE_SERVICE_PROVIDER"
        );

        String token = jwtService.generateToken(
                1L,
                "+237690123456",
                roles
        );

        assertEquals(
                roles,
                jwtService.extractRoles(token)
        );
    }

    @Test
    void shouldExtractExpiration() {

        String token = jwtService.generateToken(
                1L,
                "+237690123456",
                List.of("ROLE_CUSTOMER")
        );

        Date expiration = jwtService.extractExpiration(token);

        assertNotNull(expiration);
        assertTrue(expiration.after(new Date()));
    }

    @Test
    void shouldRejectTokenSignedWithDifferentSecret() {

        byte[] differentKeyBytes = new byte[32];
        differentKeyBytes[0] = 1;

        SecretKey differentKey =
                Keys.hmacShaKeyFor(differentKeyBytes);

        String invalidToken = Jwts.builder()
                .subject("1")
                .issuedAt(new Date())
                .expiration(
                        new Date(System.currentTimeMillis() + 60000)
                )
                .signWith(differentKey)
                .compact();

        assertFalse(
                jwtService.isTokenValid(invalidToken)
        );
    }

    @Test
    void shouldRejectMalformedToken() {

        assertFalse(
                jwtService.isTokenValid("this-is-not-a-jwt")
        );
    }

    @Test
    void shouldRejectExpiredToken() {

        Date now = new Date();

        String expiredToken = Jwts.builder()
                .subject("1")
                .claim("phoneNumber", "+237690123456")
                .issuedAt(new Date(now.getTime() - 120000))
                .expiration(new Date(now.getTime() - 60000))
                .signWith(
                        Keys.hmacShaKeyFor(
                                Base64.getDecoder().decode(SECRET)
                        )
                )
                .compact();

        assertFalse(
                jwtService.isTokenValid(expiredToken)
        );
    }

    @Test
    void shouldRejectTokenWithoutExpiration() {

        String token = Jwts.builder()
                .subject("1")
                .issuedAt(new Date())
                .signWith(
                        Keys.hmacShaKeyFor(
                                Base64.getDecoder().decode(SECRET)
                        )
                )
                .compact();

        assertFalse(
                jwtService.isTokenValid(token)
        );
    }
}

