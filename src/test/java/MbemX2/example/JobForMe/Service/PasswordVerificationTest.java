package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Config.PasswordEncoderConfig;
import MbemX2.example.JobForMe.Dto.Auth.AuthenticationResponseDto;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.UserRepository;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Login against the real password encoder and database (in-memory H2): what the production
 * password check accepts and refuses. Each test is rolled back.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PasswordVerificationTest {

    @Autowired private AuthenticationService authenticationService;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private User account(String email, String storedPassword) {
        User user = User.createCustomer("Login Check", "+2376908" + (System.nanoTime() % 100000), email);
        if (storedPassword != null) {
            user.updatePasswordHash(storedPassword);
        }
        return userRepository.saveAndFlush(user);
    }

    @Test
    void theApplicationUsesBCrypt() {
        String hash = new PasswordEncoderConfig().passwordEncoder().encode("Correct-Pass-1");
        assertTrue(hash.startsWith("$2a$10$"), "BCrypt, strength 10");
        assertTrue(passwordEncoder.matches("Correct-Pass-1", hash));
    }

    @Test
    void aBCryptHashedPasswordLogsInWithItsRolesAndEmailIsCaseInsensitive() {
        account("login.ok@example.com", passwordEncoder.encode("Correct-Pass-1"));

        AuthenticationResponseDto response = authenticationService.login(" LOGIN.OK@example.com ", "Correct-Pass-1");

        assertNotNull(response.accessToken());
        assertTrue(response.roles().contains("CUSTOMER"));
    }

    @Test
    void aWrongPasswordIsRefused() {
        account("login.wrong@example.com", passwordEncoder.encode("Correct-Pass-1"));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> authenticationService.login("login.wrong@example.com", "correct-pass-1"));
        assertEquals("Invalid email or password.", error.getMessage());
    }

    @Test
    void aPasswordStoredAsPlainTextCanNeverLogIn() {
        // E.g. a row inserted by hand in the database with the password itself instead of a hash.
        account("login.plain@example.com", "Correct-Pass-1");

        assertThrows(IllegalArgumentException.class,
                () -> authenticationService.login("login.plain@example.com", "Correct-Pass-1"));
    }

    @Test
    void anAccountWithoutPasswordAndAnUnknownEmailAreRefusedWithTheSameMessage() {
        account("login.nopass@example.com", null);

        assertEquals("Invalid email or password.", assertThrows(IllegalArgumentException.class,
                () -> authenticationService.login("login.nopass@example.com", "anything")).getMessage());
        assertEquals("Invalid email or password.", assertThrows(IllegalArgumentException.class,
                () -> authenticationService.login("nobody@example.com", "anything")).getMessage());
    }

    @Test
    void hashesFromOtherBCryptToolsAreAccepted() {
        // $2y$ (PHP, htpasswd) and $2b$ are accepted by Spring's BCryptPasswordEncoder.
        String a = passwordEncoder.encode("Correct-Pass-1");
        account("login.2y@example.com", "$2y$" + a.substring(4));

        assertNotNull(authenticationService.login("login.2y@example.com", "Correct-Pass-1").accessToken());
    }

    @Test
    void logsNeverContainTheFullEmail() {
        assertEquals("a***@example.com", AuthenticationService.maskEmail(" admin@example.com"));
        assertEquals("***", AuthenticationService.maskEmail("no-at-sign"));
    }
}
