package MbemX2.example.JobForMe.integration.auth;

import MbemX2.example.JobForMe.Config.AdminBootstrapProperties;
import MbemX2.example.JobForMe.Dto.Auth.AuthenticationResponseDto;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Service.AdminBootstrapService;
import MbemX2.example.JobForMe.Service.AdminBootstrapService.Outcome;
import MbemX2.example.JobForMe.Service.AuthenticationService;
import MbemX2.example.JobForMe.enums.RoleName;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The whole path with the real BCrypt encoder, database (in-memory H2) and login:
 * ADMIN_PASSWORD at creation -> later mismatch -> controlled reset -> login. Rolled back.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AdminPasswordResetIntegrationTest {

    private static final String EMAIL = "reset.admin@example.com";
    private static final String PHONE = "+237690770001";

    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private AuthenticationService authenticationService;

    private Outcome bootstrap(String password, String phone, boolean reset) {
        return new AdminBootstrapService(new AdminBootstrapProperties(EMAIL, password, phone, null, reset),
                userRepository, passwordEncoder).bootstrap();
    }

    private boolean canLogIn(String password) {
        try {
            authenticationService.login(EMAIL, password);
            return true;
        } catch (IllegalArgumentException refused) {
            return false;
        }
    }

    @Test
    void aChangedAdminPasswordOnlyTakesEffectWithTheResetFlag() {
        assertEquals(Outcome.CREATED, bootstrap("First-Admin-Pass1", PHONE, false));

        // ADMIN_PASSWORD changed later, without the flag: the stored password is kept (the production symptom).
        assertEquals(Outcome.ALREADY_ADMIN, bootstrap("Second-Admin-Pass2", PHONE, false));
        assertFalse(canLogIn("Second-Admin-Pass2"));
        assertTrue(canLogIn("First-Admin-Pass1"));

        // One start with ADMIN_RESET_PASSWORD=true applies it.
        assertEquals(Outcome.PASSWORD_RESET, bootstrap("Second-Admin-Pass2", PHONE, true));
        assertTrue(canLogIn("Second-Admin-Pass2"));
        assertFalse(canLogIn("First-Admin-Pass1"));

        AuthenticationResponseDto login = authenticationService.login(EMAIL, "Second-Admin-Pass2");
        assertEquals(Set.of("ADMIN", "CUSTOMER"), Set.copyOf(login.roles()), "roles are untouched");
    }

    @Test
    void theResetNeedsTheAccountsVerifiedPhoneNumber() {
        bootstrap("First-Admin-Pass1", PHONE, false);
        String hashBefore = userRepository.findByEmailIgnoreCase(EMAIL).orElseThrow().getPasswordHash();

        assertEquals(Outcome.INVALID_SETTINGS, bootstrap("Second-Admin-Pass2", "+237699999999", true));

        assertEquals(hashBefore, userRepository.findByEmailIgnoreCase(EMAIL).orElseThrow().getPasswordHash());
        assertTrue(canLogIn("First-Admin-Pass1"));
    }

    @Test
    void aResetNeverPromotesOrChangesAnotherAccount() {
        User other = User.createCustomer("Other", "+237690770002", "other.user@example.com");
        other.updatePasswordHash(passwordEncoder.encode("Other-Pass-2026"));
        userRepository.saveAndFlush(other);
        bootstrap("First-Admin-Pass1", PHONE, false);

        bootstrap("Second-Admin-Pass2", PHONE, true);

        User reloaded = userRepository.findByEmailIgnoreCase("other.user@example.com").orElseThrow();
        assertFalse(reloaded.getRoles().contains(RoleName.ADMIN));
        assertTrue(passwordEncoder.matches("Other-Pass-2026", reloaded.getPasswordHash()));
    }

    @Test
    void aValueWithATrailingSpaceIsRefusedInsteadOfBecomingAnUntypablePassword() {
        assertEquals(Outcome.INVALID_SETTINGS, bootstrap("First-Admin-Pass1 ", PHONE, false));
        assertTrue(userRepository.findByEmailIgnoreCase(EMAIL).isEmpty());
    }
}
