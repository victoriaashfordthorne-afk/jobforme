package MbemX2.example.JobForMe.integration.Controller;

import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Security.JwtService;
import MbemX2.example.JobForMe.Service.GoogleAccountService;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * An account created by Google sign-in (no phone number, no SMS step) uses the API like any other
 * account, with its database roles, through the real security chain. Rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class GoogleOnlyAccountWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private GoogleAccountService googleAccountService;
    @Autowired private UserRepository userRepository;
    @Autowired private JwtService jwtService;

    private String bearer(User user) {
        List<String> roles = new ArrayList<>(user.getRoles().stream().map(Enum::name).toList());
        return "Bearer " + jwtService.generateToken(user.getId(), user.getPhoneNumber(), roles);
    }

    @Test
    void aGoogleOnlyCustomerIsSavedWithoutAPhoneAndCanUseTheApi() throws Exception {
        User user = googleAccountService.createGoogleAccount("google-sub-901", "google.only@example.com", "Google Only", null);
        userRepository.flush();

        assertNull(userRepository.findById(user.getId()).orElseThrow().getPhoneNumber());

        mockMvc.perform(get("/api/users/me").header("Authorization", bearer(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("google.only@example.com"))
                .andExpect(jsonPath("$.phoneNumber").value(nullValue()))
                .andExpect(jsonPath("$.roles", contains("CUSTOMER")));
    }

    @Test
    void aGoogleOnlyCustomerIsStillRefusedTheAdminApi() throws Exception {
        User user = googleAccountService.createGoogleAccount("google-sub-902", "google.customer@example.com", "G C", null);
        userRepository.flush();

        mockMvc.perform(get("/api/admin/users").header("Authorization", bearer(user)))
                .andExpect(status().isForbidden());
    }

    @Test
    void severalGoogleOnlyAccountsCanExistBecauseMissingPhonesDoNotCollide() {
        googleAccountService.createGoogleAccount("google-sub-903", "first.google@example.com", "First", null);
        googleAccountService.createGoogleAccount("google-sub-904", "second.google@example.com", "Second", null);

        assertDoesNotThrow(userRepository::flush);
    }

    @Test
    void anAdministratorsRolesComeFromTheDatabaseWhateverTheTokenSays() throws Exception {
        User admin = User.createCustomer("Db Admin", "+237690930001", "db.admin@example.com");
        admin.grantAdministratorRole();
        admin = userRepository.saveAndFlush(admin);

        // A token that (wrongly) lists only CUSTOMER still gets ADMIN access, because roles are read
        // from the database: an administrator is never downgraded by the token.
        String customerOnlyToken = "Bearer " + jwtService.generateToken(admin.getId(), admin.getPhoneNumber(), List.of("CUSTOMER"));
        mockMvc.perform(get("/api/admin/users").header("Authorization", customerOnlyToken))
                .andExpect(status().isOk());
    }
}
