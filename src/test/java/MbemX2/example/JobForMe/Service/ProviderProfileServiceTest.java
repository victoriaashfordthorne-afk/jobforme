package MbemX2.example.JobForMe.Service;



import MbemX2.example.JobForMe.Dto.Provider.ProviderProfileRequestDto;
import MbemX2.example.JobForMe.Dto.Provider.ProviderProfileResponseDto;
import MbemX2.example.JobForMe.Dto.Provider.ProviderSummaryDto;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.ProviderStatus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProviderProfileServiceTest {

    @Mock
    private ProviderProfileRepository providerProfileRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CreditService creditService;

    @InjectMocks
    private ProviderProfileService providerProfileService;

    private User user;
    private ProviderProfile profile;

    private ProviderProfileRequestDto request;

    @BeforeEach
    void setUp() {

        user = User.createCustomer(
                "John Mbarga",
                "+237674140178",
                "john@example.com"
        );

        ReflectionTestUtils.setField(user, "id", 1L);

        profile = ProviderProfile.create(
                user,
                "Bonamoussadi",
                Set.of("PLUMBING", "ELECTRICITY")
        );

        ReflectionTestUtils.setField(profile, "id", 10L);

        request = new ProviderProfileRequestDto(
                "Bonamoussadi",
                Set.of("PLUMBING", "ELECTRICITY")
        );
    }

    // --------------------------------------------------
    // CREATE PROFILE
    // --------------------------------------------------

    @Test
    void createProfile_shouldCreateAndReturnProfile() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(providerProfileRepository.existsByUser(user))
                .thenReturn(false);

        when(providerProfileRepository.save(any(ProviderProfile.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ProviderProfileResponseDto result =
                providerProfileService.createProfile(1L, request);

        assertNotNull(result);
        assertEquals(1L, result.userId());
        assertEquals("Bonamoussadi", result.neighborhood());
        assertEquals(Set.of("PLUMBING", "ELECTRICITY"), result.skills());

        verify(providerProfileRepository).save(any(ProviderProfile.class));
    }

    @Test
    void createProfile_shouldThrowExceptionWhenUserDoesNotExist() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> providerProfileService.createProfile(1L, request)
        );

        verify(providerProfileRepository, never()).save(any());
    }

    @Test
    void createProfile_shouldThrowExceptionWhenProfileAlreadyExists() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(providerProfileRepository.existsByUser(user))
                .thenReturn(true);

        assertThrows(
                IllegalArgumentException.class,
                () -> providerProfileService.createProfile(1L, request)
        );

        verify(providerProfileRepository, never()).save(any());
    }

    // --------------------------------------------------
    // GET PROFILE BY ID
    // --------------------------------------------------

    @Test
    void getProfileById_shouldReturnProfile() {

        when(providerProfileRepository.findById(10L))
                .thenReturn(Optional.of(profile));

        ProviderProfileResponseDto result =
                providerProfileService.getProfileById(10L);

        assertNotNull(result);
        assertEquals(10L, result.id());
        assertEquals(1L, result.userId());
    }

    @Test
    void getProfileById_shouldThrowExceptionWhenProfileDoesNotExist() {

        when(providerProfileRepository.findById(10L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> providerProfileService.getProfileById(10L)
        );
    }

    // --------------------------------------------------
    // GET PROFILE BY USER ID
    // --------------------------------------------------

    @Test
    void getProfileByUserId_shouldReturnProfile() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(providerProfileRepository.findByUser(user))
                .thenReturn(Optional.of(profile));

        ProviderProfileResponseDto result =
                providerProfileService.getProfileByUserId(1L);

        assertNotNull(result);
        assertEquals(10L, result.id());
        assertEquals(1L, result.userId());
    }

    @Test
    void getProfileByUserId_shouldThrowExceptionWhenUserDoesNotExist() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> providerProfileService.getProfileByUserId(1L)
        );
    }

    @Test
    void getProfileByUserId_shouldThrowExceptionWhenProfileDoesNotExist() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(providerProfileRepository.findByUser(user))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> providerProfileService.getProfileByUserId(1L)
        );
    }

    // --------------------------------------------------
    // GET ALL PROFILES
    // --------------------------------------------------

    @Test
    void getAllProfiles_shouldReturnAllProfiles() {

        when(providerProfileRepository.findAll())
                .thenReturn(List.of(profile));

        List<ProviderProfileResponseDto> result =
                providerProfileService.getAllProfiles();

        assertEquals(1, result.size());
        assertEquals(10L, result.get(0).id());
    }

    @Test
    void getAllProfiles_shouldReturnEmptyListWhenNoProfilesExist() {

        when(providerProfileRepository.findAll())
                .thenReturn(List.of());

        List<ProviderProfileResponseDto> result =
                providerProfileService.getAllProfiles();

        assertTrue(result.isEmpty());
    }

    // --------------------------------------------------
    // ACTIVATE PROFILE
    // --------------------------------------------------

    @Test
    void activateProfile_shouldActivateProfileAndAwardInitialBonus() {

        ReflectionTestUtils.setField(user, "profilePhoto", "profile-photo.jpg");

        when(providerProfileRepository.findById(10L))
                .thenReturn(Optional.of(profile));

        when(userRepository.save(user))
                .thenReturn(user);

        when(providerProfileRepository.save(profile))
                .thenReturn(profile);

        ProviderProfileResponseDto result =
                providerProfileService.activateProfile(10L);

        assertNotNull(result);
        assertEquals(ProviderStatus.ACTIVE, profile.getProviderStatus());

        verify(userRepository).save(user);
        verify(providerProfileRepository).save(profile);
        verify(creditService).awardInitialBonus(1L);
    }

    @Test
    void activateProfile_shouldNotActivateWhenProfileDoesNotExist() {

        when(providerProfileRepository.findById(10L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> providerProfileService.activateProfile(10L)
        );

        verify(creditService, never()).awardInitialBonus(any());
    }

    @Test
    void activateProfile_shouldCallBonusServiceEvenWhenAlreadyActive() {

        ReflectionTestUtils.setField(
                profile,
                "providerStatus",
                ProviderStatus.ACTIVE
        );

        when(providerProfileRepository.findById(10L))
                .thenReturn(Optional.of(profile));

        when(userRepository.save(user))
                .thenReturn(user);

        when(providerProfileRepository.save(profile))
                .thenReturn(profile);

        providerProfileService.activateProfile(10L);

        verify(creditService).awardInitialBonus(1L);
    }

    // --------------------------------------------------
    // SUSPEND PROFILE
    // --------------------------------------------------

    @Test
    void suspendProfile_shouldSuspendActiveProfile() {

        ReflectionTestUtils.setField(
                profile,
                "providerStatus",
                ProviderStatus.ACTIVE
        );

        when(providerProfileRepository.findById(10L))
                .thenReturn(Optional.of(profile));

        when(userRepository.save(user))
                .thenReturn(user);

        when(providerProfileRepository.save(profile))
                .thenReturn(profile);

        ProviderProfileResponseDto result =
                providerProfileService.suspendProfile(10L);

        assertNotNull(result);
        assertEquals(ProviderStatus.SUSPENDED, profile.getProviderStatus());

        verify(userRepository).save(user);
        verify(providerProfileRepository).save(profile);
    }

    @Test
    void suspendProfile_shouldThrowExceptionWhenProfileDoesNotExist() {

        when(providerProfileRepository.findById(10L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> providerProfileService.suspendProfile(10L)
        );
    }

    // --------------------------------------------------
    // UPDATE PROFILE
    // --------------------------------------------------

    @Test
    void updateProfile_shouldUpdateExistingProfile() {

        ProviderProfileRequestDto updateRequest =
                new ProviderProfileRequestDto(
                        "Deido",
                        Set.of("CLEANING", "GARDENING")
                );

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(providerProfileRepository.findByUser(user))
                .thenReturn(Optional.of(profile));

        when(providerProfileRepository.save(profile))
                .thenReturn(profile);

        ProviderProfileResponseDto result =
                providerProfileService.updateProfile(1L, updateRequest);

        assertNotNull(result);
        assertEquals("Deido", profile.getNeighborhood());
        assertEquals(Set.of("CLEANING", "GARDENING"), profile.getSkills());

        verify(providerProfileRepository).save(profile);
    }

    @Test
    void updateProfile_shouldThrowExceptionWhenUserDoesNotExist() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> providerProfileService.updateProfile(1L, request)
        );
    }

    @Test
    void updateProfile_shouldThrowExceptionWhenProfileDoesNotExist() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(providerProfileRepository.findByUser(user))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> providerProfileService.updateProfile(1L, request)
        );
    }

    // --------------------------------------------------
    // PUBLIC PROFILE
    // --------------------------------------------------

    @Test
    void getPublicProfileById_shouldReturnPublicProfile() {

        when(providerProfileRepository.findById(10L))
                .thenReturn(Optional.of(profile));

        ProviderSummaryDto result =
                providerProfileService.getPublicProfileById(10L);

        assertNotNull(result);
        assertEquals(10L, result.id());
        assertEquals("John Mbarga", result.fullName());
        assertEquals("Bonamoussadi", result.neighborhood());
    }

    @Test
    void getPublicProfileById_shouldThrowExceptionWhenProfileDoesNotExist() {

        when(providerProfileRepository.findById(10L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> providerProfileService.getPublicProfileById(10L)
        );
    }

    @Test
    void getAllPublicProfiles_shouldReturnOnlyActiveProfiles() {

        ProviderProfile activeProfile = ProviderProfile.create(
                user,
                "Bonamoussadi",
                Set.of("PLUMBING")
        );

        ReflectionTestUtils.setField(activeProfile, "id", 11L);
        ReflectionTestUtils.setField(
                activeProfile,
                "providerStatus",
                ProviderStatus.ACTIVE
        );

        ProviderProfile inactiveProfile = ProviderProfile.create(
                user,
                "Deido",
                Set.of("CLEANING")
        );

        ReflectionTestUtils.setField(inactiveProfile, "id", 12L);

        when(providerProfileRepository.findAll())
                .thenReturn(List.of(activeProfile, inactiveProfile));

        List<ProviderSummaryDto> result =
                providerProfileService.getAllPublicProfiles();

        assertEquals(1, result.size());
        assertEquals(11L, result.get(0).id());
    }

    @Test
    void getAllPublicProfiles_shouldReturnEmptyListWhenNoActiveProfilesExist() {

        when(providerProfileRepository.findAll())
                .thenReturn(List.of(profile));

        List<ProviderSummaryDto> result =
                providerProfileService.getAllPublicProfiles();

        assertTrue(result.isEmpty());
    }

    // --------------------------------------------------
    // ACTIVATE MY PROFILE
    // --------------------------------------------------

    @Test
    void activateMyProfile_shouldActivateAuthenticatedUsersProfile() {

        ReflectionTestUtils.setField(user, "profilePhoto", "profile-photo.jpg");

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(providerProfileRepository.findByUser(user))
                .thenReturn(Optional.of(profile));

        when(userRepository.save(user))
                .thenReturn(user);

        when(providerProfileRepository.save(profile))
                .thenReturn(profile);

        ProviderProfileResponseDto result =
                providerProfileService.activateMyProfile(1L);

        assertNotNull(result);
        assertEquals(ProviderStatus.ACTIVE, profile.getProviderStatus());

        verify(creditService).awardInitialBonus(1L);
    }

    @Test
    void activateMyProfile_shouldThrowExceptionWhenUserDoesNotExist() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> providerProfileService.activateMyProfile(1L)
        );

        verify(creditService, never()).awardInitialBonus(any());
    }

    @Test
    void activateMyProfile_shouldThrowExceptionWhenProfileDoesNotExist() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(providerProfileRepository.findByUser(user))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> providerProfileService.activateMyProfile(1L)
        );

        verify(creditService, never()).awardInitialBonus(any());
    }
}

