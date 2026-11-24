package MbemX2.example.JobForMe.integration.user;




import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.AccountStatus;
import MbemX2.example.JobForMe.enums.RoleName;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class UserRepositoryIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        userRepository.deleteAll();
    }

    @Test
    void shouldSaveUserSuccessfully() {

        User user = User.createCustomer(
                "John Mbarga",
                "+237690123456",
                "john@example.com"
        );

        User savedUser = userRepository.saveAndFlush(user);

        assertNotNull(savedUser.getId());
        assertEquals("John Mbarga", savedUser.getFullName());
        assertEquals("+237690123456", savedUser.getPhoneNumber());
        assertEquals("john@example.com", savedUser.getEmail());
    }

    @Test
    void shouldFindUserByPhoneNumber() {

        User user = User.createCustomer(
                "John Mbarga",
                "+237690123456",
                "john@example.com"
        );

        userRepository.saveAndFlush(user);

        Optional<User> result =
                userRepository.findByPhoneNumber("+237690123456");

        assertTrue(result.isPresent());
        assertEquals("John Mbarga", result.get().getFullName());
    }

    @Test
    void shouldCheckIfPhoneNumberExists() {

        User user = User.createCustomer(
                "John Mbarga",
                "+237690123456",
                "john@example.com"
        );

        userRepository.saveAndFlush(user);

        assertTrue(
                userRepository.existsByPhoneNumber("+237690123456")
        );

        assertFalse(
                userRepository.existsByPhoneNumber("+237699999999")
        );
    }

    @Test
    void shouldPersistCustomerRoleAndAccountStatus() {

        User user = User.createCustomer(
                "John Mbarga",
                "+237690123456",
                "john@example.com"
        );

        User savedUser = userRepository.saveAndFlush(user);

        Optional<User> result =
                userRepository.findById(savedUser.getId());

        assertTrue(result.isPresent());

        User retrievedUser = result.get();

        assertTrue(
                retrievedUser.getRoles().contains(RoleName.CUSTOMER)
        );

        assertEquals(
                AccountStatus.ACTIVE,
                retrievedUser.getAccountStatus()
        );
    }

    @Test
    void shouldFindUserByEmailIgnoringCase() {

        User user = User.createCustomer(
                "John Mbarga",
                "+237690123456",
                "john@example.com"
        );

        userRepository.saveAndFlush(user);

        Optional<User> result =
                userRepository.findByEmailIgnoreCase(
                        "JOHN@EXAMPLE.COM"
                );

        assertTrue(result.isPresent());
        assertEquals("John Mbarga", result.get().getFullName());
    }
}

