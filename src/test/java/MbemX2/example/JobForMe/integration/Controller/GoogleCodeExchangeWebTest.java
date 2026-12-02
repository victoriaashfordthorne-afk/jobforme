package MbemX2.example.JobForMe.integration.Controller;

import MbemX2.example.JobForMe.Dto.Auth.AuthenticationResponseDto;
import MbemX2.example.JobForMe.Security.GoogleLoginCodeStore;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** POST /api/auth/google/exchange and the Google entry point, through the real security chain. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GoogleCodeExchangeWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private GoogleLoginCodeStore codeStore;

    private static String body(String code) {
        return "{\"code\":\"" + code + "\"}";
    }

    @Test
    void aValidCodeIsExchangedOnceForTheSignInResult() throws Exception {
        String code = codeStore.issue(new AuthenticationResponseDto(
                "jwt-token", "Bearer", 1_800_000L, 5L, "Ama", "+237690900002", "ama@example.com", Set.of("CUSTOMER")));

        mockMvc.perform(post("/api/auth/google/exchange").contentType(MediaType.APPLICATION_JSON).content(body(code)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("jwt-token"))
                .andExpect(jsonPath("$.roles[0]").value("CUSTOMER"));

        mockMvc.perform(post("/api/auth/google/exchange").contentType(MediaType.APPLICATION_JSON).content(body(code)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("This Google sign-in has expired. Please sign in with Google again."));
    }

    @Test
    void anUnknownOrMissingCodeIsRefused() throws Exception {
        mockMvc.perform(post("/api/auth/google/exchange").contentType(MediaType.APPLICATION_JSON).content(body("nope")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/auth/google/exchange").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void theGoogleButtonStartsTheOAuth2RedirectToGoogle() throws Exception {
        mockMvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location",
                        org.hamcrest.Matchers.startsWith("https://accounts.google.com/o/oauth2/v2/auth")));
    }
}
