package MbemX2.example.JobForMe.integration.provider;




import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ProviderProfileRepositoryIntegrationTest {

    @Autowired
    private ProviderProfileRepository providerProfileRepository;

    @Autowired
    private UserRepository userRepository;

    private User user;

    @BeforeEach
    void setUp() {

        providerProfileRepository.deleteAll();
        userRepository.deleteAll();

        user = userRepository.saveAndFlush(
                User.createCustomer(
                        "John Mbarga",
                        "+237690123456",
                        "john@example.com"
                )
        );
    }

    private ProviderProfile createProviderProfile() {

        return ProviderProfile.create(
                user,
                "Douala",
                Set.of("PLUMBING", "ELECTRICAL")
        );
    }

    @Test
    void shouldSaveProviderProfileSuccessfully() {

        ProviderProfile savedProfile =
                providerProfileRepository.saveAndFlush(
                        createProviderProfile()
                );

        assertNotNull(savedProfile.getId());
        assertEquals(user.getId(), savedProfile.getUser().getId());
        assertEquals("Douala", savedProfile.getNeighborhood());
    }

    @Test
    void shouldFindProviderProfileByUser() {

        providerProfileRepository.saveAndFlush(
                createProviderProfile()
        );

        Optional<ProviderProfile> result =
                providerProfileRepository.findByUser(user);

        assertTrue(result.isPresent());
        assertEquals("Douala", result.get().getNeighborhood());
    }

    @Test
    void shouldCheckIfProviderProfileExistsForUser() {

        assertFalse(providerProfileRepository.existsByUser(user));

        providerProfileRepository.saveAndFlush(
                createProviderProfile()
        );

        assertTrue(providerProfileRepository.existsByUser(user));
    }

    @Test
    void shouldFindProviderProfileByUserForUpdate() {

        providerProfileRepository.saveAndFlush(
                createProviderProfile()
        );

        Optional<ProviderProfile> result =
                providerProfileRepository.findByUserForUpdate(user);

        assertTrue(result.isPresent());
        assertEquals(user.getId(), result.get().getUser().getId());
    }
}

