package MbemX2.example.JobForMe.integration.Controller;

import MbemX2.example.JobForMe.Config.AdminBootstrapProperties;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Security.JwtService;
import MbemX2.example.JobForMe.enums.RoleName;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * The administrator bootstrap cannot be reached by users: it is not an HTTP endpoint, it has no
 * default credentials, and profile updates cannot add the ADMIN role.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AdminBootstrapExposureTest {

    @Autowired private ApplicationContext context;
    @Autowired private AdminBootstrapProperties bootstrapProperties;
    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository userRepository;

    @Test
    void noHttpRouteLeadsToTheBootstrap() {
        RequestMappingHandlerMapping mapping = context.getBean("requestMappingHandlerMapping", RequestMappingHandlerMapping.class);

        mapping.getHandlerMethods().forEach((info, method) -> {
            assertFalse(method.getBeanType().getSimpleName().contains("Bootstrap"), info.toString());
            assertFalse(info.toString().toLowerCase().contains("bootstrap"), info.toString());
        });
    }

    @Test
    void thereAreNoDefaultCredentialsAndItDoesNotRunInTests() {
        assertFalse(bootstrapProperties.isConfigured(), "ADMIN_EMAIL must have no default value");
        assertTrue(bootstrapProperties.password() == null || bootstrapProperties.password().isEmpty());
        assertTrue(bootstrapProperties.phoneNumber() == null || bootstrapProperties.phoneNumber().isEmpty());
        assertFalse(bootstrapProperties.resetPassword(), "ADMIN_RESET_PASSWORD must default to false");
        assertFalse(context.containsBean("adminBootstrapRunner"));
    }

    @Test
    void aCustomerCannotGiveThemselvesTheAdminRoleThroughTheProfileApi() throws Exception {
        User customer = userRepository.save(
                User.createCustomer("Plain Customer", "+237690810001", "plain.customer@example.com"));
        String token = "Bearer " + jwtService.generateToken(customer.getId(), customer.getPhoneNumber(), List.of("CUSTOMER"));

        mockMvc.perform(put("/api/users/me").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Plain Customer\",\"email\":\"plain.customer@example.com\",\"roles\":[\"ADMIN\"]}"));

        assertFalse(userRepository.findById(customer.getId()).orElseThrow().getRoles().contains(RoleName.ADMIN));
    }
}
