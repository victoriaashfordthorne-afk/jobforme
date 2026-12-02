package MbemX2.example.JobForMe.integration.Controller;

import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.JobRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Security.JwtService;
import MbemX2.example.JobForMe.enums.JobCategory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Step 5 job deletion endpoints through the real HTTP layer and security. Rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class JobDeletionEndpointsWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository userRepository;
    @Autowired private JobRepository jobRepository;

    private User admin;
    private User customer;
    private Job job;

    @BeforeEach
    void setUp() {
        admin = User.createCustomer("Delete Web Admin", "+237690700001", "delete.web.admin@example.com");
        admin.grantAdministratorRole();
        admin = userRepository.save(admin);
        customer = userRepository.save(
                User.createCustomer("Delete Web Customer", "+237690700002", "delete.web.customer@example.com"));
        job = jobRepository.save(Job.create(customer, "Peindre le salon", "Deux murs.",
                JobCategory.PAINTING, "Akwa", null, new BigDecimal("15000")));
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user.getId(), user.getPhoneNumber(),
                user.getRoles().stream().map(Enum::name).toList());
    }

    @Test
    void anAdministratorDeletesAJobWithAReason() throws Exception {
        mockMvc.perform(delete("/api/admin/jobs/{id}", job.getId()).header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Offre frauduleuse.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELETED"));
    }

    @Test
    void theReasonIsRequired() throws Exception {
        mockMvc.perform(delete("/api/admin/jobs/{id}", job.getId()).header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.reason").value("A reason for deleting the job is required."));
    }

    @Test
    void aCustomerCannotUseTheAdministratorRoute() throws Exception {
        mockMvc.perform(delete("/api/admin/jobs/{id}", job.getId()).header("Authorization", bearer(customer))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Mine.\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void deletingTwiceIsAConflict() throws Exception {
        mockMvc.perform(delete("/api/jobs/{id}", job.getId()).header("Authorization", bearer(customer)))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/jobs/{id}", job.getId()).header("Authorization", bearer(customer)))
                .andExpect(status().isConflict());
    }
}
