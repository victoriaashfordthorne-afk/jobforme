package MbemX2.example.JobForMe.Security;

import MbemX2.example.JobForMe.Dto.Auth.AuthenticationResponseDto;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One-time codes that hand a Google sign-in result from the backend to the Angular app.
 *
 * <p>After Google redirects back, the browser is sent to the app with a random code in the URL
 * (never the JWT itself). The app exchanges the code once, within 60 seconds, through
 * POST /api/auth/google/exchange. Codes live in memory: this assumes one backend instance,
 * which is the Render set-up; a restart simply makes pending codes expire.</p>
 */
@Component
public class GoogleLoginCodeStore {

    static final long VALIDITY_SECONDS = 60;
    private static final SecureRandom RANDOM = new SecureRandom();

    private record Entry(AuthenticationResponseDto response, Instant expiresAt) {
    }

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();
    private final Clock clock;

    public GoogleLoginCodeStore() {
        this(Clock.systemUTC());
    }

    GoogleLoginCodeStore(Clock clock) {
        this.clock = clock;
    }

    /** Stores the sign-in result and returns a new single-use code (43 URL-safe characters). */
    public String issue(AuthenticationResponseDto response) {
        removeExpired();

        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String code = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        entries.put(code, new Entry(response, clock.instant().plusSeconds(VALIDITY_SECONDS)));
        return code;
    }

    /** The sign-in result for this code, once: the code is removed even when it has expired. */
    public Optional<AuthenticationResponseDto> redeem(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }

        Entry entry = entries.remove(code.trim());

        if (entry == null || clock.instant().isAfter(entry.expiresAt())) {
            return Optional.empty();
        }

        return Optional.of(entry.response());
    }

    private void removeExpired() {
        Instant now = clock.instant();
        entries.values().removeIf(entry -> now.isAfter(entry.expiresAt()));
    }
}
