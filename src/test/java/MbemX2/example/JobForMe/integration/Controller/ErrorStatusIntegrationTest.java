package MbemX2.example.JobForMe.integration.Controller;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Request errors against the real application (security, controllers and error handling as
 * configured), for an authenticated administrator. These used to return 500.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ErrorStatusIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(roles = "ADMIN")
    void unknownPaymentStatusInPathReturns400() throws Exception {
        mockMvc.perform(get("/api/admin/payments/status/NOT_A_STATUS"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid value for parameter 'status'."))
                .andExpect(jsonPath("$.path").value("/api/admin/payments/status/NOT_A_STATUS"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void unknownApiAddressReturns404() throws Exception {
        mockMvc.perform(get("/api/this-endpoint-does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("The requested resource was not found."));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void wrongMethodOnExistingEndpointReturns405() throws Exception {
        mockMvc.perform(delete("/api/credit-packages"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(header().string("Allow", containsString("POST")));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void wrongContentTypeReturns415() throws Exception {
        mockMvc.perform(post("/api/credit-packages")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("not json"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void validationErrorsAreStill400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/credit-packages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"description\":\"d\",\"creditQuantity\":1,\"price\":100,\"active\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.name").exists());
    }

    @Test
    void unauthenticatedRequestIsStill401() throws Exception {
        mockMvc.perform(get("/api/this-endpoint-does-not-exist"))
                .andExpect(status().isUnauthorized());
    }
}
