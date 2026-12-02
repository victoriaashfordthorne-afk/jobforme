package MbemX2.example.JobForMe.integration.Controller;

import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Security.JwtService;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The complete administrator access chain through the real security configuration:
 * login → JWT → roles loaded from the database → ADMIN-only endpoints. Rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminAccessWebTest {

    private static final String PASSWORD = "Admin-Pass-2026";

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private User user(String name, String phone, String email) {
        User user = User.createCustomer(name, phone, email);
        user.updatePasswordHash(passwordEncoder.encode(PASSWORD));
        return userRepository.save(user);
    }

    private String bearer(User user, List<String> rolesInToken) {
        return "Bearer " + jwtService.generateToken(user.getId(), user.getPhoneNumber(), rolesInToken);
    }

    @Test
    void anAdministratorLogsInAndReachesTheAdminApi() throws Exception {
        User admin = user("Access Admin", "+237690800001", "access.admin@example.com");
        admin.grantAdministratorRole();
        userRepository.save(admin);

        String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"access.admin@example.com\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles", hasItem("ADMIN")))
                .andReturn().getResponse().getContentAsString();

        String token = body.replaceAll(".*\"accessToken\":\"([^\"]+)\".*", "$1");

        mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/payments").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles", hasItem("ADMIN")));
    }

    @Test
    void customersAndProvidersAreForbidden() throws Exception {
        User customer = user("Access Customer", "+237690800002", "access.customer@example.com");
        User provider = user("Access Provider", "+237690800003", "access.provider@example.com");
        provider.grantServiceProviderRole();
        userRepository.save(provider);

        mockMvc.perform(get("/api/admin/users").header("Authorization", bearer(customer, List.of("CUSTOMER"))))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", bearer(provider, List.of("CUSTOMER", "SERVICE_PROVIDER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void withoutAValidTokenTheAnswerIs401() throws Exception {
        mockMvc.perform(get("/api/admin/users")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/users").header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rolesComeFromTheDatabaseNotFromTheToken() throws Exception {
        // A customer who puts ADMIN in a token is still refused: roles are read from the database.
        User customer = user("Forged Roles", "+237690800004", "forged.roles@example.com");
        mockMvc.perform(get("/api/admin/users").header("Authorization", bearer(customer, List.of("ADMIN"))))
                .andExpect(status().isForbidden());

        // An account made administrator after signing in is accepted with its existing token.
        String oldToken = bearer(customer, List.of("CUSTOMER"));
        customer.grantAdministratorRole();
        userRepository.saveAndFlush(customer);
        mockMvc.perform(get("/api/admin/users").header("Authorization", oldToken))
                .andExpect(status().isOk());
    }
}
