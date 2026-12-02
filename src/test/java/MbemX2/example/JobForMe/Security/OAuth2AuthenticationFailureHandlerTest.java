
package MbemX2.example.JobForMe.Security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** A failed or cancelled Google sign-in sends the browser back to the Angular app. */
class OAuth2AuthenticationFailureHandlerTest {

    private OAuth2AuthenticationFailureHandler failureHandler;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        failureHandler = new OAuth2AuthenticationFailureHandler("http://localhost:4200");
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void executeFailureHandler() throws Exception {
        failureHandler.onAuthenticationFailure(
                request,
                response,
                new BadCredentialsException("Google authentication failed")
        );
    }

    @Test
    void shouldRedirectToTheAppWithAGenericFailure() throws Exception {
        executeFailureHandler();

        assertEquals("http://localhost:4200/auth/google/callback?error=failed", response.getRedirectedUrl());
    }

    @Test
    void shouldReportACancelledConsentAsCancelled() throws Exception {
        failureHandler.onAuthenticationFailure(request, response,
                new OAuth2AuthenticationException(new OAuth2Error("access_denied")));

        assertEquals("http://localhost:4200/auth/google/callback?error=cancelled", response.getRedirectedUrl());
    }

    @Test
    void shouldNotExposeTheExceptionDetails() throws Exception {
        executeFailureHandler();

        assertFalse(response.getRedirectedUrl().contains("Google authentication failed"));
    }

    @Test
    void shouldSetNoStoreCacheHeader() throws Exception {
        executeFailureHandler();

        assertEquals("no-store", response.getHeader("Cache-Control"));
    }

    @Test
    void shouldClearSecurityContextAfterAuthenticationFailure() throws Exception {
        Authentication authentication =
                UsernamePasswordAuthenticationToken.authenticated(
                        "test-user",
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER"))
                );

        SecurityContextHolder.getContext().setAuthentication(authentication);

        assertNotNull(SecurityContextHolder.getContext().getAuthentication());

        executeFailureHandler();

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }
}
