
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Rating.RatingRequestDto;
import MbemX2.example.JobForMe.Dto.Rating.RatingResponseDto;
import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.JobApplication;
import MbemX2.example.JobForMe.Entity.Mission;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.Rating;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.MissionRepository;
import MbemX2.example.JobForMe.Repository.RatingRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.MissionStatus;

import jakarta.persistence.EntityNotFoundException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RatingServiceTest {

    @Mock
    private RatingRepository ratingRepository;

    @Mock
    private MissionRepository missionRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private RatingService ratingService;

    private Mission completedMission;
    private User customer;
    private User provider;

    private final Long missionId = 1L;
    private final Long customerId = 10L;
    private final Long providerId = 20L;
    private final Long outsiderId = 30L;

    @BeforeEach
    void setUp() {

        customer = mock(User.class);
        provider = mock(User.class);

        completedMission = createMission(
                customerId,
                providerId,
                MissionStatus.COMPLETED
        );
    }

    // ----------------------------------------------------
    // Helper methods
    // ----------------------------------------------------

    private Mission createMission(
            Long customerUserId,
            Long providerUserId,
            MissionStatus status) {

        Mission mission = mock(Mission.class);
        JobApplication application = mock(JobApplication.class);
        Job job = mock(Job.class);
        ProviderProfile profile = mock(ProviderProfile.class);

        User missionCustomer = mock(User.class);
        User missionProvider = mock(User.class);

        lenient().when(mission.getMissionStatus()).thenReturn(status);
        lenient().when(mission.getApplication()).thenReturn(application);

        lenient().when(application.getJob()).thenReturn(job);
        lenient().when(job.getCustomer()).thenReturn(missionCustomer);

        lenient().when(missionCustomer.getId()).thenReturn(customerUserId);

        lenient().when(application.getProviderProfile()).thenReturn(profile);
        lenient().when(profile.getUser()).thenReturn(missionProvider);

        lenient().when(missionProvider.getId()).thenReturn(providerUserId);

        return mission;
    }

    private void mockUser(Long userId, User user) {

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));
    }

    private void mockUserDetails(User user) {

        when(user.getFullName())
                .thenReturn("Test User");

        when(user.getProfilePhoto())
                .thenReturn("https://example.com/photo.jpg");
    }

    private Rating createRating(
            Mission mission,
            User reviewer,
            Integer score,
            String comment) {

        Rating rating = Rating.create(
                mission,
                reviewer,
                score,
                comment
        );

        ReflectionTestUtils.setField(rating, "id", 1L);

        ReflectionTestUtils.setField(
                rating,
                "createdAt",
                LocalDateTime.now()
        );

        return rating;
    }

    // ----------------------------------------------------
    // submitRating() tests
    // ----------------------------------------------------

    @Test
    void submitRating_shouldSaveRatingSuccessfully() {

        RatingRequestDto request =
                new RatingRequestDto(5, "Excellent service");

        mockUser(customerId, customer);
        mockUserDetails(customer);

        when(missionRepository.findById(missionId))
                .thenReturn(Optional.of(completedMission));

        when(ratingRepository.existsByMissionAndReviewer(
                completedMission, customer))
                .thenReturn(false);

        when(ratingRepository.save(any(Rating.class)))
                .thenAnswer(invocation -> {
                    Rating saved = invocation.getArgument(0);

                    ReflectionTestUtils.setField(saved, "id", 1L);
                    ReflectionTestUtils.setField(
                            saved,
                            "createdAt",
                            LocalDateTime.now()
                    );

                    return saved;
                });

        RatingResponseDto response = ratingService.submitRating(
                missionId,
                customerId,
                request
        );

        assertNotNull(response);
        assertEquals(1L, response.id());
        assertEquals(5, response.score());
        assertEquals("Excellent service", response.comment());
        assertEquals("Test User", response.reviewer().fullName());

        verify(ratingRepository).save(any(Rating.class));
    }

    @Test
    void submitRating_shouldAllowServiceProviderToRate() {

        RatingRequestDto request =
                new RatingRequestDto(4, "Good experience");

        mockUser(providerId, provider);
        mockUserDetails(provider);

        when(missionRepository.findById(missionId))
                .thenReturn(Optional.of(completedMission));

        when(ratingRepository.existsByMissionAndReviewer(
                completedMission, provider))
                .thenReturn(false);

        when(ratingRepository.save(any(Rating.class)))
                .thenAnswer(invocation -> {
                    Rating saved = invocation.getArgument(0);

                    ReflectionTestUtils.setField(saved, "id", 2L);
                    ReflectionTestUtils.setField(
                            saved,
                            "createdAt",
                            LocalDateTime.now()
                    );

                    return saved;
                });

        RatingResponseDto response = ratingService.submitRating(
                missionId,
                providerId,
                request
        );

        assertNotNull(response);
        assertEquals(4, response.score());

        verify(ratingRepository).save(any(Rating.class));
    }

    @Test
    void submitRating_shouldThrowExceptionWhenMissionIsNotCompleted() {

        Mission mission = createMission(
                customerId,
                providerId,
                MissionStatus.IN_PROGRESS
        );

        when(missionRepository.findById(missionId))
                .thenReturn(Optional.of(mission));

        mockUser(customerId, customer);

        RatingRequestDto request =
                new RatingRequestDto(5, "Excellent");

        assertThrows(
                IllegalStateException.class,
                () -> ratingService.submitRating(
                        missionId,
                        customerId,
                        request
                )
        );

        verify(ratingRepository, never()).save(any(Rating.class));
    }

    @Test
    void submitRating_shouldRejectUnauthorizedUser() {

        mockUser(outsiderId, mock(User.class));

        when(missionRepository.findById(missionId))
                .thenReturn(Optional.of(completedMission));

        RatingRequestDto request =
                new RatingRequestDto(5, "Excellent");

        assertThrows(
                IllegalArgumentException.class,
                () -> ratingService.submitRating(
                        missionId,
                        outsiderId,
                        request
                )
        );

        verify(ratingRepository, never()).save(any(Rating.class));
    }

    @Test
    void submitRating_shouldRejectDuplicateRating() {

        mockUser(customerId, customer);

        when(missionRepository.findById(missionId))
                .thenReturn(Optional.of(completedMission));

        when(ratingRepository.existsByMissionAndReviewer(
                completedMission, customer))
                .thenReturn(true);

        RatingRequestDto request =
                new RatingRequestDto(5, "Excellent");

        assertThrows(
                IllegalStateException.class,
                () -> ratingService.submitRating(
                        missionId,
                        customerId,
                        request
                )
        );

        verify(ratingRepository, never()).save(any(Rating.class));
    }

    @Test
    void submitRating_shouldThrowExceptionWhenMissionDoesNotExist() {

        when(missionRepository.findById(missionId))
                .thenReturn(Optional.empty());

        RatingRequestDto request =
                new RatingRequestDto(5, "Excellent");

        assertThrows(
                EntityNotFoundException.class,
                () -> ratingService.submitRating(
                        missionId,
                        customerId,
                        request
                )
        );

        verifyNoInteractions(userRepository);
        verify(ratingRepository, never()).save(any(Rating.class));
    }

    @Test
    void submitRating_shouldThrowExceptionWhenUserDoesNotExist() {

        when(missionRepository.findById(missionId))
                .thenReturn(Optional.of(completedMission));

        when(userRepository.findById(customerId))
                .thenReturn(Optional.empty());

        RatingRequestDto request =
                new RatingRequestDto(5, "Excellent");

        assertThrows(
                EntityNotFoundException.class,
                () -> ratingService.submitRating(
                        missionId,
                        customerId,
                        request
                )
        );

        verify(ratingRepository, never()).save(any(Rating.class));
    }

    @Test
    void submitRating_shouldRejectInvalidScore() {

        mockUser(customerId, customer);

        when(missionRepository.findById(missionId))
                .thenReturn(Optional.of(completedMission));

        RatingRequestDto request =
                new RatingRequestDto(6, "Invalid score");

        assertThrows(
                IllegalArgumentException.class,
                () -> ratingService.submitRating(
                        missionId,
                        customerId,
                        request
                )
        );

        verify(ratingRepository, never()).save(any(Rating.class));
    }

    // ----------------------------------------------------
    // getRatingsByMission() tests
    // ----------------------------------------------------

    @Test
    void getRatingsByMission_shouldReturnRatingsForCustomer() {

        // No userRepository lookup is required for this method.
        mockUserDetails(customer);

        Rating rating = createRating(
                completedMission,
                customer,
                5,
                "Excellent service"
        );

        when(missionRepository.findById(missionId))
                .thenReturn(Optional.of(completedMission));

        when(ratingRepository.findByMission(completedMission))
                .thenReturn(List.of(rating));

        List<RatingResponseDto> responses =
                ratingService.getRatingsByMission(
                        missionId,
                        customerId
                );

        assertEquals(1, responses.size());
        assertEquals(5, responses.get(0).score());
        assertEquals("Excellent service", responses.get(0).comment());
    }

    @Test
    void getRatingsByMission_shouldAllowServiceProvider() {

        // No userRepository lookup is required for this method.
        mockUserDetails(customer);

        Rating rating = createRating(
                completedMission,
                customer,
                4,
                "Good service"
        );

        when(missionRepository.findById(missionId))
                .thenReturn(Optional.of(completedMission));

        when(ratingRepository.findByMission(completedMission))
                .thenReturn(List.of(rating));

        List<RatingResponseDto> responses =
                ratingService.getRatingsByMission(
                        missionId,
                        providerId
                );

        assertEquals(1, responses.size());
        assertEquals(4, responses.get(0).score());
    }

    @Test
    void getRatingsByMission_shouldRejectUnauthorizedUser() {

        Mission mission = createMission(
                customerId,
                providerId,
                MissionStatus.COMPLETED
        );

        when(missionRepository.findById(missionId))
                .thenReturn(Optional.of(mission));

        assertThrows(
                IllegalArgumentException.class,
                () -> ratingService.getRatingsByMission(
                        missionId,
                        outsiderId
                )
        );

        verify(ratingRepository, never()).findByMission(any());
    }

    @Test
    void getRatingsByMission_shouldReturnEmptyListWhenNoRatingsExist() {

        when(missionRepository.findById(missionId))
                .thenReturn(Optional.of(completedMission));

        when(ratingRepository.findByMission(completedMission))
                .thenReturn(List.of());

        List<RatingResponseDto> responses =
                ratingService.getRatingsByMission(
                        missionId,
                        customerId
                );

        assertNotNull(responses);
        assertTrue(responses.isEmpty());
    }

    @Test
    void getRatingsByMission_shouldThrowExceptionWhenMissionDoesNotExist() {

        when(missionRepository.findById(missionId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> ratingService.getRatingsByMission(
                        missionId,
                        customerId
                )
        );

        verify(ratingRepository, never()).findByMission(any());
    }

    // ----------------------------------------------------
    // getRatingsByReviewer() tests
    // ----------------------------------------------------

    @Test
    void getRatingsByReviewer_shouldReturnUserRatings() {

        mockUser(customerId, customer);
        mockUserDetails(customer);

        Rating rating = createRating(
                completedMission,
                customer,
                5,
                "Excellent service"
        );

        when(ratingRepository.findByReviewer(customer))
                .thenReturn(List.of(rating));

        List<RatingResponseDto> responses =
                ratingService.getRatingsByReviewer(customerId);

        assertNotNull(responses);
        assertEquals(1, responses.size());
        assertEquals(5, responses.get(0).score());
        assertEquals("Excellent service", responses.get(0).comment());

        verify(ratingRepository).findByReviewer(customer);
    }

    @Test
    void getRatingsByReviewer_shouldReturnEmptyListWhenNoRatingsExist() {

        mockUser(customerId, customer);

        when(ratingRepository.findByReviewer(customer))
                .thenReturn(List.of());

        List<RatingResponseDto> responses =
                ratingService.getRatingsByReviewer(customerId);

        assertNotNull(responses);
        assertTrue(responses.isEmpty());
    }

    @Test
    void getRatingsByReviewer_shouldThrowExceptionWhenUserDoesNotExist() {

        when(userRepository.findById(customerId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> ratingService.getRatingsByReviewer(customerId)
        );

        verify(ratingRepository, never()).findByReviewer(any());
    }
}
