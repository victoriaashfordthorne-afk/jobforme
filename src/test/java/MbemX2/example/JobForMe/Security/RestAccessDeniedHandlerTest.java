
package MbemX2.example.JobForMe.Security;

import MbemX2.example.JobForMe.exception.ApiErrorResponse;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;

import static org.junit.jupiter.api.Assertions.*;

class RestAccessDeniedHandlerTest {

    private RestAccessDeniedHandler accessDeniedHandler;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();

        accessDeniedHandler = new RestAccessDeniedHandler(objectMapper);

        request = new MockHttpServletRequest();
        request.setRequestURI("/api/admin/users");

        response = new MockHttpServletResponse();
    }

    @Test
    void shouldReturnForbiddenStatus() throws Exception {
        accessDeniedHandler.handle(
                request,
                response,
                new AccessDeniedException("Access denied")
        );

        assertEquals(403, response.getStatus());
    }

    @Test
    void shouldReturnJsonContentType() throws Exception {
        accessDeniedHandler.handle(
                request,
                response,
                new AccessDeniedException("Access denied")
        );

        assertTrue(
                response.getContentType().startsWith(
                        MediaType.APPLICATION_JSON_VALUE
                )
        );
    }

    @Test
    void shouldUseUtf8CharacterEncoding() throws Exception {
        accessDeniedHandler.handle(
                request,
                response,
                new AccessDeniedException("Access denied")
        );

        assertEquals("UTF-8", response.getCharacterEncoding());
    }

    @Test
    void shouldPreventCachingOfForbiddenResponse() throws Exception {
        accessDeniedHandler.handle(
                request,
                response,
                new AccessDeniedException("Access denied")
        );

        assertEquals("no-store", response.getHeader("Cache-Control"));
    }

    @Test
    void shouldReturnStandardizedApiErrorResponse() throws Exception {
        accessDeniedHandler.handle(
                request,
                response,
                new AccessDeniedException("Access denied")
        );

        ApiErrorResponse error = objectMapper.readValue(
                response.getContentAsString(),
                ApiErrorResponse.class
        );

        assertEquals(403, error.status());
        assertEquals("Forbidden", error.error());
        assertEquals(
                "You do not have permission to access this resource.",
                error.message()
        );
        assertEquals("/api/admin/users", error.path());
        assertNotNull(error.timestamp());
    }
}
