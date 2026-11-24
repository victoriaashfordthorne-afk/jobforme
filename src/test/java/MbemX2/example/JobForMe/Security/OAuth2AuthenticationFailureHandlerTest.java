
package MbemX2.example.JobForMe.Security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OAuth2AuthenticationFailureHandlerTest {

    private OAuth2AuthenticationFailureHandler failureHandler;
    private ObjectMapper objectMapper;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        failureHandler = new OAuth2AuthenticationFailureHandler(objectMapper);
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
    void shouldReturnUnauthorizedStatus() throws Exception {
        executeFailureHandler();

        assertEquals(HttpStatus.UNAUTHORIZED.value(), response.getStatus());
    }

    @Test
    void shouldReturnJsonContentType() throws Exception {
        executeFailureHandler();

        String contentType = response.getContentType();

        assertNotNull(contentType);
        assertTrue(
                contentType.startsWith(MediaType.APPLICATION_JSON_VALUE),
                "Response must have application/json content type"
        );
    }

    @Test
    void shouldUseUtf8CharacterEncoding() throws Exception {
        executeFailureHandler();

        assertEquals("UTF-8", response.getCharacterEncoding());
    }

    @Test
    void shouldSetNoStoreCacheHeader() throws Exception {
        executeFailureHandler();

        assertEquals("no-store", response.getHeader("Cache-Control"));
    }

    @Test
    void shouldReturnCorrectJsonErrorResponse() throws Exception {
        executeFailureHandler();

        JsonNode json = objectMapper.readTree(response.getContentAsString());

        assertEquals(
                "GOOGLE_AUTHENTICATION_FAILED",
                json.get("status").asText()
        );

        assertEquals(
                "Google authentication failed. Please try again.",
                json.get("message").asText()
        );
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
