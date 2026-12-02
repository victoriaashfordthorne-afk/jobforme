package MbemX2.example.JobForMe.integration.Controller;

import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Security.OAuth2AuthenticationSuccessHandler;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * POST /api/auth/google/link: a Google identity is attached to an existing account only after the
 * account's password is given, within 5 attempts per Google sign-in. Rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class GoogleAccountLinkWebTest {

    private static final String GOOGLE_SUBJECT = "google-sub-777";
    private static final String EMAIL = "owner@example.com";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private User account;

    @BeforeEach
    void setUp() {
        User user = User.createCustomer("Account Owner", "+237690820001", EMAIL);
        user.updatePasswordHash(passwordEncoder.encode("Owner-Pass-2026"));
        account = userRepository.save(user);
    }

    /** The session the success handler leaves after a Google sign-in with status=link_required. */
    private MockHttpSession pendingLink() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("PENDING_GOOGLE_SUBJECT", GOOGLE_SUBJECT);
        session.setAttribute("PENDING_GOOGLE_EMAIL", EMAIL);
        session.setAttribute("PENDING_GOOGLE_NAME", "Google Name");
        session.setAttribute(OAuth2AuthenticationSuccessHandler.GOOGLE_LINK_USER_ID, account.getId());
        session.setAttribute(OAuth2AuthenticationSuccessHandler.GOOGLE_LINK_ATTEMPTS, 0);
        return session;
    }

    private static String password(String value) {
        return "{\"password\":\"" + value + "\"}";
    }

    @Test
    void theOwnersPasswordLinksGoogleAndSignsIn() throws Exception {
        MockHttpSession session = pendingLink();

        mockMvc.perform(post("/api/auth/google/link").session(session)
                        .contentType(MediaType.APPLICATION_JSON).content(password("Owner-Pass-2026")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(account.getId()))
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        assertEquals(GOOGLE_SUBJECT, userRepository.findById(account.getId()).orElseThrow().getGoogleSubject());
        assertTrue(session.isInvalid(), "the pending Google session ends after linking");
    }

    @Test
    void someoneWhoDoesNotKnowThePasswordCannotLinkTheAccount() throws Exception {
        // E.g. the real owner of the Google email facing an account registered first by someone else,
        // or anybody holding a Google account with that email: no password, no link.
        MockHttpSession session = pendingLink();

        mockMvc.perform(post("/api/auth/google/link").session(session)
                        .contentType(MediaType.APPLICATION_JSON).content(password("guess-1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Incorrect password."));

        assertNull(userRepository.findById(account.getId()).orElseThrow().getGoogleSubject());
    }

    @Test
    void fiveWrongPasswordsEndThePendingSignIn() throws Exception {
        MockHttpSession session = pendingLink();

        for (int i = 1; i <= 5; i++) {
            mockMvc.perform(post("/api/auth/google/link").session(session)
                            .contentType(MediaType.APPLICATION_JSON).content(password("guess-" + i)))
                    .andExpect(status().isBadRequest());
        }

        assertTrue(session.isInvalid());
        mockMvc.perform(post("/api/auth/google/link").session(session)
                        .contentType(MediaType.APPLICATION_JSON).content(password("Owner-Pass-2026")))
                .andExpect(status().isConflict());
        assertNull(userRepository.findById(account.getId()).orElseThrow().getGoogleSubject());
    }

    @Test
    void withoutAPendingGoogleSignInNothingCanBeLinked() throws Exception {
        mockMvc.perform(post("/api/auth/google/link")
                        .contentType(MediaType.APPLICATION_JSON).content(password("Owner-Pass-2026")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Your Google sign-in has expired. Please sign in with Google again."));

        // A session for a NEW Google user (phone_required) has no account to link to.
        MockHttpSession newUser = pendingLink();
        newUser.removeAttribute(OAuth2AuthenticationSuccessHandler.GOOGLE_LINK_USER_ID);
        mockMvc.perform(post("/api/auth/google/link").session(newUser)
                        .contentType(MediaType.APPLICATION_JSON).content(password("Owner-Pass-2026")))
                .andExpect(status().isConflict());

        assertNull(userRepository.findById(account.getId()).orElseThrow().getGoogleSubject());
    }
}
