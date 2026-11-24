package MbemX2.example.JobForMe.integration.rating;




import MbemX2.example.JobForMe.Dto.Rating.RatingRequestDto;
import MbemX2.example.JobForMe.Dto.Rating.RatingResponseDto;
import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.JobApplication;
import MbemX2.example.JobForMe.Entity.Mission;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.Rating;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.JobApplicationRepository;
import MbemX2.example.JobForMe.Repository.JobRepository;
import MbemX2.example.JobForMe.Repository.MissionRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.RatingRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Service.RatingService;
import MbemX2.example.JobForMe.enums.JobCategory;
import MbemX2.example.JobForMe.enums.MissionStatus;

import jakarta.persistence.EntityNotFoundException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RatingServiceIntegrationTest {

    @Autowired
    private RatingService ratingService;

    @Autowired
    private RatingRepository ratingRepository;

    @Autowired
    private MissionRepository missionRepository;

    @Autowired
    private JobApplicationRepository jobApplicationRepository;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private ProviderProfileRepository providerProfileRepository;

    @Autowired
    private UserRepository userRepository;

    private User customer;
    private User provider;
    private User outsider;

    private ProviderProfile providerProfile;
    private Mission mission;

    @BeforeEach
    void setUp() {

        customer = userRepository.save(
                User.createCustomer(
                        "Rating Customer",
                        "671000001",
                        "rating.customer@test.com"
                )
        );

        provider = userRepository.save(
                User.createCustomer(
                        "Rating Provider",
                        "671000002",
                        "rating.provider@test.com"
                )
        );

        outsider = userRepository.save(
                User.createCustomer(
                        "Rating Outsider",
                        "671000003",
                        "rating.outsider@test.com"
                )
        );

        providerProfile = providerProfileRepository.save(
                ProviderProfile.create(
                        provider,
                        "Bonamoussadi",
                        Set.of("PLUMBING")
                )
        );

        Job job = jobRepository.save(
                Job.create(
                        customer,
                        "Repair a leaking pipe",
                        "Repair a leaking kitchen pipe.",
                        JobCategory.PLUMBING,
                        "Bonamoussadi",
                        LocalDate.now().plusDays(3),
                        BigDecimal.valueOf(50000)
                )
        );

        JobApplication application = JobApplication.create(
                job,
                providerProfile,
                "I can complete this plumbing work.",
                1
        );

        application.accept();

        application = jobApplicationRepository.save(application);

        mission = missionRepository.save(
                Mission.create(application)
        );
    }

    private void completeMission() {

        mission.start();

        mission.confirmCompletion(customer);

        mission.confirmCompletion(provider);

        missionRepository.save(mission);

        assertEquals(
                MissionStatus.COMPLETED,
                mission.getMissionStatus()
        );
    }

    private RatingResponseDto submitCustomerRating() {

        completeMission();

        return ratingService.submitRating(
                mission.getId(),
                customer.getId(),
                new RatingRequestDto(
                        5,
                        "Excellent service and very professional."
                )
        );
    }

    @Test
    void submitRating_shouldSaveRatingSuccessfully() {

        completeMission();

        RatingResponseDto response = ratingService.submitRating(
                mission.getId(),
                customer.getId(),
                new RatingRequestDto(
                        5,
                        "Excellent service."
                )
        );

        assertNotNull(response.id());
        assertEquals(5, response.score());
        assertEquals("Excellent service.", response.comment());
        assertNotNull(response.createdAt());

        assertEquals(1, ratingRepository.count());
    }

    @Test
    void submitRating_shouldAllowProviderToRateCustomer() {

        completeMission();

        RatingResponseDto response = ratingService.submitRating(
                mission.getId(),
                provider.getId(),
                new RatingRequestDto(
                        4,
                        "Good customer."
                )
        );

        assertNotNull(response.id());
        assertEquals(4, response.score());
        assertEquals("Good customer.", response.comment());
    }

    @Test
    void submitRating_shouldRejectRatingBeforeMissionCompletion() {

        assertEquals(
                MissionStatus.AGREED,
                mission.getMissionStatus()
        );

        assertThrows(
                IllegalStateException.class,
                () -> ratingService.submitRating(
                        mission.getId(),
                        customer.getId(),
                        new RatingRequestDto(
                                5,
                                "Good service."
                        )
                )
        );

        assertEquals(0, ratingRepository.count());
    }

    @Test
    void submitRating_shouldRejectOutsider() {

        completeMission();

        assertThrows(
                IllegalArgumentException.class,
                () -> ratingService.submitRating(
                        mission.getId(),
                        outsider.getId(),
                        new RatingRequestDto(
                                5,
                                "Good service."
                        )
                )
        );

        assertEquals(0, ratingRepository.count());
    }

    @Test
    void submitRating_shouldRejectDuplicateRatingFromSameReviewer() {

        completeMission();

        ratingService.submitRating(
                mission.getId(),
                customer.getId(),
                new RatingRequestDto(
                        5,
                        "First rating."
                )
        );

        assertThrows(
                IllegalStateException.class,
                () -> ratingService.submitRating(
                        mission.getId(),
                        customer.getId(),
                        new RatingRequestDto(
                                4,
                                "Second rating."
                        )
                )
        );

        assertEquals(1, ratingRepository.count());
    }

    @Test
    void submitRating_shouldAllowBothParticipantsToRate() {

        completeMission();

        RatingResponseDto customerRating =
                ratingService.submitRating(
                        mission.getId(),
                        customer.getId(),
                        new RatingRequestDto(
                                5,
                                "Excellent provider."
                        )
                );

        RatingResponseDto providerRating =
                ratingService.submitRating(
                        mission.getId(),
                        provider.getId(),
                        new RatingRequestDto(
                                4,
                                "Good customer."
                        )
                );

        assertNotNull(customerRating.id());
        assertNotNull(providerRating.id());

        assertEquals(2, ratingRepository.count());
    }

    @Test
    void submitRating_shouldRejectUnknownMission() {

        assertThrows(
                EntityNotFoundException.class,
                () -> ratingService.submitRating(
                        999999L,
                        customer.getId(),
                        new RatingRequestDto(
                                5,
                                "Good service."
                        )
                )
        );
    }

    @Test
    void submitRating_shouldRejectUnknownReviewer() {

        completeMission();

        assertThrows(
                EntityNotFoundException.class,
                () -> ratingService.submitRating(
                        mission.getId(),
                        999999L,
                        new RatingRequestDto(
                                5,
                                "Good service."
                        )
                )
        );
    }

    @Test
    void submitRating_shouldRejectNullScore() {

        completeMission();

        assertThrows(
                IllegalArgumentException.class,
                () -> ratingService.submitRating(
                        mission.getId(),
                        customer.getId(),
                        new RatingRequestDto(
                                null,
                                "No score."
                        )
                )
        );
    }

    @Test
    void submitRating_shouldRejectScoreBelowOne() {

        completeMission();

        assertThrows(
                IllegalArgumentException.class,
                () -> ratingService.submitRating(
                        mission.getId(),
                        customer.getId(),
                        new RatingRequestDto(
                                0,
                                "Invalid score."
                        )
                )
        );
    }

    @Test
    void submitRating_shouldRejectScoreAboveFive() {

        completeMission();

        assertThrows(
                IllegalArgumentException.class,
                () -> ratingService.submitRating(
                        mission.getId(),
                        customer.getId(),
                        new RatingRequestDto(
                                6,
                                "Invalid score."
                        )
                )
        );
    }

    @Test
    void submitRating_shouldAllowRatingWithoutComment() {

        completeMission();

        RatingResponseDto response = ratingService.submitRating(
                mission.getId(),
                customer.getId(),
                new RatingRequestDto(
                        5,
                        null
                )
        );

        assertNotNull(response.id());
        assertEquals(5, response.score());
        assertNull(response.comment());
    }

    @Test
    void getRatingsByMission_shouldReturnMissionRatings() {

        completeMission();

        ratingService.submitRating(
                mission.getId(),
                customer.getId(),
                new RatingRequestDto(
                        5,
                        "Excellent provider."
                )
        );

        ratingService.submitRating(
                mission.getId(),
                provider.getId(),
                new RatingRequestDto(
                        4,
                        "Good customer."
                )
        );

        List<RatingResponseDto> ratings =
                ratingService.getRatingsByMission(
                        mission.getId(),
                        customer.getId()
                );

        assertEquals(2, ratings.size());

        assertTrue(
                ratings.stream().anyMatch(
                        rating -> rating.score().equals(5)
                )
        );

        assertTrue(
                ratings.stream().anyMatch(
                        rating -> rating.score().equals(4)
                )
        );
    }

    @Test
    void getRatingsByMission_shouldAllowAssignedProvider() {

        completeMission();

        ratingService.submitRating(
                mission.getId(),
                customer.getId(),
                new RatingRequestDto(
                        5,
                        "Excellent provider."
                )
        );

        List<RatingResponseDto> ratings =
                ratingService.getRatingsByMission(
                        mission.getId(),
                        provider.getId()
                );

        assertEquals(1, ratings.size());
    }

    @Test
    void getRatingsByMission_shouldRejectOutsider() {

        completeMission();

        assertThrows(
                IllegalArgumentException.class,
                () -> ratingService.getRatingsByMission(
                        mission.getId(),
                        outsider.getId()
                )
        );
    }

    @Test
    void getRatingsByMission_shouldRejectUnknownMission() {

        assertThrows(
                EntityNotFoundException.class,
                () -> ratingService.getRatingsByMission(
                        999999L,
                        customer.getId()
                )
        );
    }

    @Test
    void getRatingsByReviewer_shouldReturnReviewerRatings() {

        completeMission();

        ratingService.submitRating(
                mission.getId(),
                customer.getId(),
                new RatingRequestDto(
                        5,
                        "Excellent provider."
                )
        );

        List<RatingResponseDto> ratings =
                ratingService.getRatingsByReviewer(
                        customer.getId()
                );

        assertEquals(1, ratings.size());
        assertEquals(5, ratings.get(0).score());
    }

    @Test
    void getRatingsByReviewer_shouldReturnEmptyListWhenNoRatingsExist() {

        List<RatingResponseDto> ratings =
                ratingService.getRatingsByReviewer(
                        customer.getId()
                );

        assertNotNull(ratings);
        assertTrue(ratings.isEmpty());
    }

    @Test
    void getRatingsByReviewer_shouldRejectUnknownReviewer() {

        assertThrows(
                EntityNotFoundException.class,
                () -> ratingService.getRatingsByReviewer(
                        999999L
                )
        );
    }
}

