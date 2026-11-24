
package MbemX2.example.JobForMe.Security;

import MbemX2.example.JobForMe.exception.ApiErrorResponse;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.*;

class RestAuthenticationEntryPointTest {

    private RestAuthenticationEntryPoint entryPoint;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();

        entryPoint = new RestAuthenticationEntryPoint(objectMapper);

        request = new MockHttpServletRequest();
        request.setRequestURI("/api/users/profile");

        response = new MockHttpServletResponse();

        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldReturnUnauthorizedStatus() throws Exception {
        entryPoint.commence(
                request,
                response,
                new BadCredentialsException("Invalid credentials")
        );

        assertEquals(401, response.getStatus());
    }

    @Test
    void shouldReturnJsonContentType() throws Exception {
        entryPoint.commence(
                request,
                response,
                new BadCredentialsException("Invalid credentials")
        );

        assertTrue(
                response.getContentType().startsWith(
                        MediaType.APPLICATION_JSON_VALUE
                )
        );
    }

    @Test
    void shouldUseUtf8CharacterEncoding() throws Exception {
        entryPoint.commence(
                request,
                response,
                new BadCredentialsException("Invalid credentials")
        );

        assertEquals("UTF-8", response.getCharacterEncoding());
    }

    @Test
    void shouldPreventCachingOfUnauthorizedResponse() throws Exception {
        entryPoint.commence(
                request,
                response,
                new BadCredentialsException("Invalid credentials")
        );

        assertEquals("no-store", response.getHeader("Cache-Control"));
    }

    @Test
    void shouldReturnStandardizedApiErrorResponse() throws Exception {
        entryPoint.commence(
                request,
                response,
                new BadCredentialsException("Invalid credentials")
        );

        ApiErrorResponse error = objectMapper.readValue(
                response.getContentAsString(),
                ApiErrorResponse.class
        );

        assertEquals(401, error.status());
        assertEquals("Unauthorized", error.error());
        assertEquals(
                "Authentication is required to access this resource.",
                error.message()
        );
        assertEquals("/api/users/profile", error.path());
        assertNotNull(error.timestamp());
    }

    @Test
    void shouldClearSecurityContext() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new org.springframework.security.authentication
                        .UsernamePasswordAuthenticationToken(
                        "test-user",
                        null
                )
        );

        entryPoint.commence(
                request,
                response,
                new BadCredentialsException("Invalid credentials")
        );

        assertNull(
                SecurityContextHolder.getContext().getAuthentication()
        );
    }
}
