package MbemX2.example.JobForMe.exception;

import MbemX2.example.JobForMe.enums.PaymentStatus;

import jakarta.persistence.EntityNotFoundException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web-layer tests for every status mapping in {@link GlobalExceptionHandler}.
 *
 * <p>A test-only controller throws each kind of error. Because it lives in the JobForMe package,
 * its exceptions count as "thrown by the application". Library-thrown exceptions are simulated
 * by giving the exception a stack trace from outside the package.</p>
 */
class GlobalExceptionHandlerWebTest {

    private static final String GENERIC_500 =
            "An unexpected server error occurred. Please try again later.";

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    /** Checks the status and that the body keeps the existing ApiErrorResponse structure. */
    private static void expectError(ResultActions result, int status, String error, String message,
                                    String path) throws Exception {
        result
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.error").value(error))
                .andExpect(jsonPath("$.message").value(message))
                .andExpect(jsonPath("$.path").value(path))
                .andExpect(jsonPath("$.validationErrors").isMap());
    }

    private static <T extends Throwable> T asLibraryException(T exception) {
        exception.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("org.hibernate.internal.SomeLibraryClass", "load", "SomeLibraryClass.java", 42)
        });
        return exception;
    }

    // ------------------------------------------------------------------
    // Business rules and application errors
    // ------------------------------------------------------------------

    @Test
    void businessRuleIllegalStateExceptionReturns409() throws Exception {
        expectError(mockMvc.perform(get("/test/business-rule")), 409, "Conflict",
                "Only pending applications can be accepted.", "/test/business-rule");
    }

    @Test
    void libraryIllegalStateExceptionStays500WithGenericMessage() throws Exception {
        expectError(mockMvc.perform(get("/test/library-state")), 500, "Internal Server Error",
                GENERIC_500, "/test/library-state");
    }

    @Test
    void entityNotFoundExceptionReturns404() throws Exception {
        expectError(mockMvc.perform(get("/test/entity-not-found")), 404, "Not Found",
                "Payment not found.", "/test/entity-not-found");
    }

    @Test
    void libraryEntityNotFoundExceptionStays500WithGenericMessage() throws Exception {
        expectError(mockMvc.perform(get("/test/library-entity-not-found")), 500, "Internal Server Error",
                GENERIC_500, "/test/library-entity-not-found");
    }

    @Test
    void securityExceptionReturns403() throws Exception {
        expectError(mockMvc.perform(get("/test/security")), 403, "Forbidden",
                "Only administrators can perform this operation.", "/test/security");
    }

    @Test
    void librarySecurityExceptionStays500WithGenericMessage() throws Exception {
        expectError(mockMvc.perform(get("/test/library-security")), 500, "Internal Server Error",
                GENERIC_500, "/test/library-security");
    }

    @Test
    void ownershipErrorReturns403() throws Exception {
        expectError(mockMvc.perform(get("/test/ownership")), 403, "Forbidden",
                "You cannot delete another user's notification.", "/test/ownership");
    }

    @Test
    void suspendedAccountReturns403() throws Exception {
        expectError(mockMvc.perform(get("/test/suspended")), 403, "Forbidden",
                "Your account is suspended. Please contact support.", "/test/suspended");
    }

    @Test
    void otpRateLimitReturns429() throws Exception {
        expectError(mockMvc.perform(get("/test/rate-limit")), 429, "Too Many Requests",
                "Please wait 60 seconds before requesting another OTP.", "/test/rate-limit");
    }

    @Test
    void smsNotConfiguredReturns503() throws Exception {
        expectError(mockMvc.perform(get("/test/sms-not-configured")), 503, "Service Unavailable",
                "SMS provider is not configured.", "/test/sms-not-configured");
    }

    // ------------------------------------------------------------------
    // Spring MVC request errors
    // ------------------------------------------------------------------

    @Test
    void invalidEnumPathVariableReturns400() throws Exception {
        expectError(mockMvc.perform(get("/test/payments/status/NOT_A_STATUS")), 400, "Bad Request",
                "Invalid value for parameter 'status'.", "/test/payments/status/NOT_A_STATUS");
    }

    @Test
    void invalidNumberParameterReturns400() throws Exception {
        expectError(mockMvc.perform(get("/test/count").param("limit", "abc")), 400, "Bad Request",
                "Invalid value for parameter 'limit'.", "/test/count");
    }

    @Test
    void missingRequiredParameterReturns400() throws Exception {
        expectError(mockMvc.perform(get("/test/search")), 400, "Bad Request",
                "Required parameter 'q' is missing.", "/test/search");
    }

    @Test
    void missingRequiredHeaderReturns400() throws Exception {
        expectError(mockMvc.perform(get("/test/header")), 400, "Bad Request",
                "Required header 'X-Request-Id' is missing.", "/test/header");
    }

    @Test
    void unknownAddressReturns404() throws Exception {
        expectError(mockMvc.perform(get("/test/this-address-does-not-exist")), 404, "Not Found",
                "The requested resource was not found.", "/test/this-address-does-not-exist");
    }

    @Test
    void wrongHttpMethodReturns405WithAllowHeader() throws Exception {
        ResultActions result = mockMvc.perform(delete("/test/business-rule"));

        expectError(result, 405, "Method Not Allowed",
                "The DELETE method is not supported for this endpoint.", "/test/business-rule");
        result.andExpect(header().string("Allow", containsString("GET")));
    }

    @Test
    void unsupportedMediaTypeReturns415() throws Exception {
        expectError(mockMvc.perform(post("/test/json")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("plain text")),
                415, "Unsupported Media Type",
                "Content type 'text/plain' is not supported for this endpoint.", "/test/json");
    }

    // ------------------------------------------------------------------
    // Existing responses that must not change
    // ------------------------------------------------------------------

    @Test
    void illegalArgumentExceptionStill400() throws Exception {
        expectError(mockMvc.perform(get("/test/illegal-argument")), 400, "Bad Request",
                "Job not found.", "/test/illegal-argument");
    }

    @Test
    void invalidJsonStill400() throws Exception {
        expectError(mockMvc.perform(post("/test/json")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ not json")),
                400, "Bad Request",
                "The request body is missing or contains invalid JSON.", "/test/json");
    }

    @Test
    void rowLockTimeoutReturns409() throws Exception {
        expectError(mockMvc.perform(get("/test/lock-timeout")), 409, "Conflict",
                "This record is being updated by another request. Please try again.", "/test/lock-timeout");
    }

    @Test
    void unexpectedExceptionStill500() throws Exception {
        expectError(mockMvc.perform(get("/test/unexpected")), 500, "Internal Server Error",
                GENERIC_500, "/test/unexpected");
    }

    @Test
    void validRequestIsUnaffected() throws Exception {
        mockMvc.perform(get("/test/search").param("q", "plomberie"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.q").value("plomberie"));
    }

    @RestController
    @RequestMapping("/test")
    static class ThrowingController {

        @GetMapping("/business-rule")
        String businessRule() {
            throw new IllegalStateException("Only pending applications can be accepted.");
        }

        @GetMapping("/library-state")
        String libraryState() {
            throw asLibraryException(new IllegalStateException("Internal library state"));
        }

        @GetMapping("/entity-not-found")
        String entityNotFound() {
            throw new EntityNotFoundException("Payment not found.");
        }

        @GetMapping("/library-entity-not-found")
        String libraryEntityNotFound() {
            throw asLibraryException(new EntityNotFoundException("Unable to find MbemX2.example.Entity with id 5"));
        }

        @GetMapping("/security")
        String security() {
            throw new SecurityException("Only administrators can perform this operation.");
        }

        @GetMapping("/library-security")
        String librarySecurity() {
            throw asLibraryException(new SecurityException("JVM permission check failed"));
        }

        @GetMapping("/ownership")
        String ownership() {
            throw new OperationForbiddenException("You cannot delete another user's notification.");
        }

        @GetMapping("/suspended")
        String suspended() {
            throw new OperationForbiddenException("Your account is suspended. Please contact support.");
        }

        @GetMapping("/rate-limit")
        String rateLimit() {
            throw new TooManyRequestsException("Please wait 60 seconds before requesting another OTP.");
        }

        @GetMapping("/sms-not-configured")
        String smsNotConfigured() {
            throw new ServiceUnavailableException("SMS provider is not configured.");
        }

        @GetMapping("/payments/status/{status}")
        String byStatus(@PathVariable PaymentStatus status) {
            return status.name();
        }

        @GetMapping("/count")
        String count(@RequestParam Integer limit) {
            return String.valueOf(limit);
        }

        @GetMapping("/search")
        Map<String, String> search(@RequestParam String q) {
            return Map.of("q", q);
        }

        @GetMapping("/header")
        String header(@RequestHeader("X-Request-Id") String requestId) {
            return requestId;
        }

        @PostMapping(value = "/json", consumes = MediaType.APPLICATION_JSON_VALUE)
        Map<String, Object> json(@RequestBody Map<String, Object> body) {
            return body;
        }

        @GetMapping("/illegal-argument")
        String illegalArgument() {
            throw new IllegalArgumentException("Job not found.");
        }

        @GetMapping("/lock-timeout")
        String lockTimeout() {
            throw new org.springframework.dao.PessimisticLockingFailureException("could not obtain lock");
        }

        @GetMapping("/unexpected")
        String unexpected() {
            throw new UnsupportedOperationException("boom");
        }
    }
}
