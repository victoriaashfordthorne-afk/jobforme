package MbemX2.example.JobForMe.integration.provider;




import MbemX2.example.JobForMe.Dto.Provider.ProviderProfileRequestDto;
import MbemX2.example.JobForMe.Dto.Provider.ProviderProfileResponseDto;
import MbemX2.example.JobForMe.Entity.CreditTransaction;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.CreditTransactionRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Service.ProviderProfileService;
import MbemX2.example.JobForMe.enums.ProviderStatus;
import MbemX2.example.JobForMe.enums.RoleName;
import MbemX2.example.JobForMe.enums.TransactionType;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ProviderProfileServiceIntegrationTest {

    @Autowired
    private ProviderProfileService providerProfileService;

    @Autowired
    private ProviderProfileRepository providerProfileRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CreditTransactionRepository creditTransactionRepository;

    private User user;

    @BeforeEach
    void setUp() {

        creditTransactionRepository.deleteAll();
        providerProfileRepository.deleteAll();
        userRepository.deleteAll();

        user = User.createCustomer(
                "John Mbarga",
                "+237690123456",
                "john@example.com"
        );

        // A profile photo is required before provider activation.
        user.updateProfile(
                "John Mbarga",
                "john@example.com",
                "https://example.com/profile.jpg"
        );

        user = userRepository.saveAndFlush(user);
    }

    private ProviderProfileRequestDto createRequest() {
        return new ProviderProfileRequestDto(
                "Bonamoussadi",
                Set.of("PLUMBING", "ELECTRICITY")
        );
    }

    private ProviderProfileResponseDto createProfile() {
        return providerProfileService.createProfile(
                user.getId(),
                createRequest()
        );
    }

    @Test
    void shouldCreateProviderProfileSuccessfully() {

        ProviderProfileResponseDto response = createProfile();

        assertNotNull(response);
        assertNotNull(response.id());
        assertEquals(user.getId(), response.userId());
        assertEquals("Bonamoussadi", response.neighborhood());
        assertEquals(
                Set.of("PLUMBING", "ELECTRICITY"),
                response.skills()
        );
        assertEquals(ProviderStatus.INCOMPLETE, response.providerStatus());
        assertEquals(0, response.creditsBalance());

        assertTrue(providerProfileRepository.existsByUser(user));
    }

    @Test
    void shouldRetrieveProviderProfileById() {

        ProviderProfileResponseDto created = createProfile();

        ProviderProfileResponseDto response =
                providerProfileService.getProfileById(created.id());

        assertNotNull(response);
        assertEquals(created.id(), response.id());
        assertEquals("Bonamoussadi", response.neighborhood());
    }

    @Test
    void shouldRetrieveProviderProfileByUserId() {

        createProfile();

        ProviderProfileResponseDto response =
                providerProfileService.getProfileByUserId(user.getId());

        assertNotNull(response);
        assertEquals(user.getId(), response.userId());
        assertEquals("Bonamoussadi", response.neighborhood());
    }

    @Test
    void shouldUpdateProviderProfileSuccessfully() {

        ProviderProfileResponseDto created = createProfile();

        ProviderProfileRequestDto updateRequest =
                new ProviderProfileRequestDto(
                        "Akwa",
                        Set.of("PLUMBING", "CARPENTRY")
                );

        ProviderProfileResponseDto response =
                providerProfileService.updateProfile(
                        user.getId(),
                        updateRequest
                );

        assertNotNull(response);
        assertEquals(created.id(), response.id());
        assertEquals("Akwa", response.neighborhood());
        assertEquals(
                Set.of("PLUMBING", "CARPENTRY"),
                response.skills()
        );
    }

    @Test
    void shouldActivateProviderAndAwardFiveInitialCredits() {

        ProviderProfileResponseDto created = createProfile();

        ProviderProfileResponseDto response =
                providerProfileService.activateProfile(created.id());

        assertEquals(ProviderStatus.ACTIVE, response.providerStatus());
        assertEquals(5, response.creditsBalance());

        User updatedUser = userRepository.findById(user.getId())
                .orElseThrow();

        assertTrue(updatedUser.getRoles().contains(RoleName.CUSTOMER));
        assertTrue(updatedUser.getRoles().contains(RoleName.SERVICE_PROVIDER));

        ProviderProfile profile = providerProfileRepository
                .findById(created.id())
                .orElseThrow();

        assertTrue(
                creditTransactionRepository
                        .existsByProviderProfileAndTransactionType(
                                profile,
                                TransactionType.INITIAL_BONUS
                        )
        );
    }

    @Test
    void shouldNotAwardInitialCreditsTwiceWhenActivatedAgain() {

        ProviderProfileResponseDto created = createProfile();

        providerProfileService.activateProfile(created.id());

        ProviderProfileResponseDto secondActivation =
                providerProfileService.activateProfile(created.id());

        assertEquals(5, secondActivation.creditsBalance());

        ProviderProfile profile = providerProfileRepository
                .findById(created.id())
                .orElseThrow();

        long bonusTransactions =
                creditTransactionRepository
                        .findByProviderProfileOrderByCreatedAtDesc(profile)
                        .stream()
                        .filter(transaction ->
                                transaction.getTransactionType()
                                        == TransactionType.INITIAL_BONUS
                        )
                        .count();

        assertEquals(1, bonusTransactions);
    }

    @Test
    void shouldSuspendProviderAndRemoveProviderRole() {

        ProviderProfileResponseDto created = createProfile();

        providerProfileService.activateProfile(created.id());

        ProviderProfileResponseDto response =
                providerProfileService.suspendProfile(created.id());

        assertEquals(ProviderStatus.SUSPENDED, response.providerStatus());

        User updatedUser = userRepository.findById(user.getId())
                .orElseThrow();

        assertTrue(updatedUser.getRoles().contains(RoleName.CUSTOMER));
        assertFalse(updatedUser.getRoles().contains(RoleName.SERVICE_PROVIDER));
    }

    @Test
    void shouldReturnOnlyActivePublicProviderProfiles() {

        ProviderProfileResponseDto created = createProfile();

        providerProfileService.activateProfile(created.id());

        assertEquals(
                1,
                providerProfileService.getAllPublicProfiles().size()
        );

        providerProfileService.suspendProfile(created.id());

        assertTrue(
                providerProfileService.getAllPublicProfiles().isEmpty()
        );
    }
}

