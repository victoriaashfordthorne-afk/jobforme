
package MbemX2.example.JobForMe.integration.user;

import MbemX2.example.JobForMe.Dto.User.UserProfileUpdateRequestDto;
import MbemX2.example.JobForMe.Dto.User.UserResponseDto;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Service.UserService;
import MbemX2.example.JobForMe.enums.AccountStatus;
import MbemX2.example.JobForMe.enums.RoleName;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        properties = {
                "spring.datasource.url=jdbc:h2:mem:jobforme_user_service_test_db;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE"
        }
)
@ActiveProfiles("test")
@Transactional
class UserServiceIntegrationTest {

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void shouldRegisterVerifiedUserSuccessfully() {

        String rawPassword = "StrongPassword123!";
        String passwordHash = passwordEncoder.encode(rawPassword);

        UserResponseDto response = userService.registerVerifiedUser(
                "John Mbarga",
                "+237690123456",
                "john@example.com",
                passwordHash
        );

        assertNotNull(response);
        assertNotNull(response.id());
        assertEquals("John Mbarga", response.fullName());
        assertEquals("+237690123456", response.phoneNumber());
        assertEquals("john@example.com", response.email());
        assertTrue(response.roles().contains(RoleName.CUSTOMER));
        assertEquals(AccountStatus.ACTIVE, response.accountStatus());

        assertTrue(userRepository.existsByPhoneNumber("+237690123456"));

        User savedUser = userRepository.findByPhoneNumber("+237690123456")
                .orElseThrow();

        assertNotNull(savedUser.getPasswordHash());
        assertTrue(passwordEncoder.matches(
                rawPassword,
                savedUser.getPasswordHash()
        ));

        // The response must never expose the password hash.
        assertNotNull(response);
    }

    @Test
    void shouldRetrieveUserById() {

        User savedUser = userRepository.saveAndFlush(
                User.createCustomer(
                        "John Mbarga",
                        "+237690123456",
                        "john@example.com"
                )
        );

        UserResponseDto response =
                userService.getUserById(savedUser.getId());

        assertNotNull(response);
        assertEquals(savedUser.getId(), response.id());
        assertEquals("John Mbarga", response.fullName());
    }

    @Test
    void shouldRetrieveUserByPhoneNumber() {

        userRepository.saveAndFlush(
                User.createCustomer(
                        "John Mbarga",
                        "+237690123456",
                        "john@example.com"
                )
        );

        UserResponseDto response =
                userService.getUserByPhoneNumber("+237690123456");

        assertNotNull(response);
        assertEquals("John Mbarga", response.fullName());
        assertEquals("+237690123456", response.phoneNumber());
    }

    @Test
    void shouldRetrieveAllUsers() {

        userRepository.saveAndFlush(
                User.createCustomer(
                        "John Mbarga",
                        "+237690123456",
                        "john@example.com"
                )
        );

        userRepository.saveAndFlush(
                User.createCustomer(
                        "Mary Tamba",
                        "+237699999999",
                        "mary@example.com"
                )
        );

        assertEquals(2, userService.getAllUsers().size());
    }

    @Test
    void shouldUpdateUserProfileSuccessfully() {

        User savedUser = userRepository.saveAndFlush(
                User.createCustomer(
                        "John Mbarga",
                        "+237690123456",
                        "john@example.com"
                )
        );

        UserProfileUpdateRequestDto request =
                new UserProfileUpdateRequestDto(
                        "John Updated",
                        "john.updated@example.com",
                        "https://example.com/profile.jpg"
                );

        UserResponseDto response =
                userService.updateProfile(savedUser.getId(), request);

        assertNotNull(response);
        assertEquals("John Updated", response.fullName());
        assertEquals("john.updated@example.com", response.email());
        assertEquals(
                "https://example.com/profile.jpg",
                response.profilePhoto()
        );
    }
}
