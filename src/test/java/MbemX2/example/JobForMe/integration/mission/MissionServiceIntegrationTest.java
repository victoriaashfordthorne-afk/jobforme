
package MbemX2.example.JobForMe.integration.mission;

import MbemX2.example.JobForMe.Dto.Mission.MissionResponseDto;
import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.JobApplication;
import MbemX2.example.JobForMe.Entity.Mission;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.JobApplicationRepository;
import MbemX2.example.JobForMe.Repository.JobRepository;
import MbemX2.example.JobForMe.Repository.MissionRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Service.MissionService;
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
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MissionServiceIntegrationTest {

    @Autowired
    private MissionService missionService;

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
    private JobApplication acceptedApplication;

    private MissionResponseDto createdMission;

    @BeforeEach
    void setUp() {

        customer = userRepository.save(
                User.createCustomer(
                        "Test Customer",
                        "670000001",
                        "customer@test.com"
                )
        );

        provider = userRepository.save(
                User.createCustomer(
                        "Test Provider",
                        "670000002",
                        "provider@test.com"
                )
        );

        outsider = userRepository.save(
                User.createCustomer(
                        "Test Outsider",
                        "670000003",
                        "outsider@test.com"
                )
        );

        providerProfile = providerProfileRepository.save(
                ProviderProfile.create(
                        provider,
                        "Bonamoussadi",
                        Set.of("PLUMBING", "ELECTRICITY")
                )
        );

        Job job = jobRepository.save(
                Job.create(
                        customer,
                        "Repair a leaking pipe",
                        "I need someone to repair a leaking pipe.",
                        JobCategory.PLUMBING,
                        "Bonamoussadi",
                        LocalDate.now().plusDays(3),
                        BigDecimal.valueOf(50000)
                )
        );

        acceptedApplication = JobApplication.create(
                job,
                providerProfile,
                "I can handle this plumbing work.",
                1
        );

        acceptedApplication.accept();

        acceptedApplication = jobApplicationRepository.save(
                acceptedApplication
        );

        createdMission = missionService.createMission(
                acceptedApplication.getId(),
                customer.getId()
        );
    }

    @Test
    void createMission_shouldCreateMissionForAcceptedApplication() {

        assertNotNull(createdMission.id());
        assertEquals(
                acceptedApplication.getId(),
                createdMission.applicationId()
        );
        assertEquals(
                MissionStatus.AGREED,
                createdMission.missionStatus()
        );

        assertFalse(createdMission.customerConfirmedCompletion());
        assertFalse(createdMission.providerConfirmedCompletion());

        assertTrue(
                missionRepository.existsByApplication(acceptedApplication)
        );
    }

    @Test
    void createMission_shouldRejectUserWhoDoesNotOwnTheJob() {

        assertThrows(
                IllegalArgumentException.class,
                () -> missionService.createMission(
                        acceptedApplication.getId(),
                        outsider.getId()
                )
        );
    }

    @Test
    void createMission_shouldRejectPendingApplication() {

        Job anotherJob = jobRepository.save(
                Job.create(
                        customer,
                        "Install a new electrical socket",
                        "Install one electrical socket.",
                        JobCategory.ELECTRICITY,
                        "Bonamoussadi",
                        LocalDate.now().plusDays(4),
                        BigDecimal.valueOf(30000)
                )
        );

        JobApplication pendingApplication =
                jobApplicationRepository.save(
                        JobApplication.create(
                                anotherJob,
                                providerProfile,
                                "I can do this work.",
                                1
                        )
                );

        assertThrows(
                IllegalStateException.class,
                () -> missionService.createMission(
                        pendingApplication.getId(),
                        customer.getId()
                )
        );
    }

    @Test
    void createMission_shouldRejectDuplicateMission() {

        assertThrows(
                IllegalStateException.class,
                () -> missionService.createMission(
                        acceptedApplication.getId(),
                        customer.getId()
                )
        );
    }

    @Test
    void createMission_shouldRejectUnknownApplication() {

        assertThrows(
                EntityNotFoundException.class,
                () -> missionService.createMission(
                        999999L,
                        customer.getId()
                )
        );
    }

    @Test
    void getMissionById_shouldAllowCustomer() {

        MissionResponseDto response = missionService.getMissionById(
                createdMission.id(),
                customer.getId()
        );

        assertEquals(createdMission.id(), response.id());
        assertEquals(MissionStatus.AGREED, response.missionStatus());
    }

    @Test
    void getMissionById_shouldAllowAssignedProvider() {

        MissionResponseDto response = missionService.getMissionById(
                createdMission.id(),
                provider.getId()
        );

        assertEquals(createdMission.id(), response.id());
    }

    @Test
    void getMissionById_shouldRejectOutsider() {

        assertThrows(
                IllegalArgumentException.class,
                () -> missionService.getMissionById(
                        createdMission.id(),
                        outsider.getId()
                )
        );
    }

    @Test
    void getMissionById_shouldRejectUnknownMission() {

        assertThrows(
                EntityNotFoundException.class,
                () -> missionService.getMissionById(
                        999999L,
                        customer.getId()
                )
        );
    }

    @Test
    void startMission_shouldChangeStatusToInProgress() {

        MissionResponseDto response = missionService.startMission(
                createdMission.id(),
                provider.getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                response.missionStatus()
        );

        assertNotNull(response.startedAt());
    }

    @Test
    void startMission_shouldRejectStartingMissionTwice() {

        missionService.startMission(
                createdMission.id(),
                provider.getId()
        );

        assertThrows(
                IllegalStateException.class,
                () -> missionService.startMission(
                        createdMission.id(),
                        provider.getId()
                )
        );
    }

    @Test
    void startMission_shouldRejectOutsider() {

        assertThrows(
                IllegalArgumentException.class,
                () -> missionService.startMission(
                        createdMission.id(),
                        outsider.getId()
                )
        );
    }

    @Test
    void requestCancellation_shouldRecordCustomerRequest() {

        MissionResponseDto response =
                missionService.requestCancellation(
                        createdMission.id(),
                        customer.getId(),
                        "The schedule no longer works."
                );

        assertEquals(
                MissionStatus.CANCELLATION_PENDING,
                response.missionStatus()
        );

        assertEquals(
                customer.getId(),
                response.cancellationRequestedById()
        );

        assertEquals(
                "The schedule no longer works.",
                response.cancellationReason()
        );
    }

    @Test
    void requestCancellation_shouldRejectOutsider() {

        assertThrows(
                IllegalArgumentException.class,
                () -> missionService.requestCancellation(
                        createdMission.id(),
                        outsider.getId(),
                        "I want to cancel this mission."
                )
        );
    }

    @Test
    void reviewCancellation_shouldCancelMissionWhenApproved() {

        missionService.requestCancellation(
                createdMission.id(),
                customer.getId(),
                "The customer cannot continue."
        );

        MissionResponseDto response =
                missionService.reviewCancellation(
                        createdMission.id(),
                        provider.getId(),
                        true,
                        "I agree to cancel the mission."
                );

        assertEquals(
                MissionStatus.CANCELLED,
                response.missionStatus()
        );

        assertEquals(
                provider.getId(),
                response.cancellationReviewedById()
        );

        assertEquals(
                "I agree to cancel the mission.",
                response.cancellationResponse()
        );

        assertNotNull(response.cancellationReviewedAt());
    }

    @Test
    void reviewCancellation_shouldRestoreAgreedStatusWhenRejected() {

        missionService.requestCancellation(
                createdMission.id(),
                customer.getId(),
                "The schedule needs to change."
        );

        MissionResponseDto response =
                missionService.reviewCancellation(
                        createdMission.id(),
                        provider.getId(),
                        false,
                        "We can agree on another schedule."
                );

        assertEquals(
                MissionStatus.AGREED,
                response.missionStatus()
        );
    }

    @Test
    void reviewCancellation_shouldRestoreInProgressWhenRejectedAfterStarting() {

        missionService.startMission(
                createdMission.id(),
                provider.getId()
        );

        missionService.requestCancellation(
                createdMission.id(),
                customer.getId(),
                "There is a scheduling problem."
        );

        MissionResponseDto response =
                missionService.reviewCancellation(
                        createdMission.id(),
                        provider.getId(),
                        false,
                        "We will continue the work."
                );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                response.missionStatus()
        );
    }

    @Test
    void reviewCancellation_shouldRejectOriginalRequester() {

        missionService.requestCancellation(
                createdMission.id(),
                customer.getId(),
                "I want to cancel."
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> missionService.reviewCancellation(
                        createdMission.id(),
                        customer.getId(),
                        true,
                        "Approved."
                )
        );
    }

    @Test
    void confirmCompletion_shouldCompleteMissionAfterBothConfirmations() {

        missionService.startMission(
                createdMission.id(),
                provider.getId()
        );

        MissionResponseDto firstConfirmation =
                missionService.confirmCompletion(
                        createdMission.id(),
                        customer.getId()
                );

        assertEquals(
                MissionStatus.COMPLETION_PENDING,
                firstConfirmation.missionStatus()
        );

        assertTrue(firstConfirmation.customerConfirmedCompletion());
        assertFalse(firstConfirmation.providerConfirmedCompletion());

        MissionResponseDto finalConfirmation =
                missionService.confirmCompletion(
                        createdMission.id(),
                        provider.getId()
                );

        assertEquals(
                MissionStatus.COMPLETED,
                finalConfirmation.missionStatus()
        );

        assertTrue(finalConfirmation.customerConfirmedCompletion());
        assertTrue(finalConfirmation.providerConfirmedCompletion());

        assertNotNull(finalConfirmation.completedAt());
    }

    @Test
    void confirmCompletion_shouldRejectOutsider() {

        missionService.startMission(
                createdMission.id(),
                provider.getId()
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> missionService.confirmCompletion(
                        createdMission.id(),
                        outsider.getId()
                )
        );
    }

    @Test
    void confirmCompletion_shouldRejectDuplicateCustomerConfirmation() {

        missionService.startMission(
                createdMission.id(),
                provider.getId()
        );

        missionService.confirmCompletion(
                createdMission.id(),
                customer.getId()
        );

        assertThrows(
                IllegalStateException.class,
                () -> missionService.confirmCompletion(
                        createdMission.id(),
                        customer.getId()
                )
        );
    }

    @Test
    void missionRepository_shouldFindMissionByApplication() {

        Mission mission = missionRepository
                .findByApplication(acceptedApplication)
                .orElseThrow();

        assertEquals(createdMission.id(), mission.getId());
    }

    @Test
    void missionRepository_shouldFindMissionsByStatus() {

        var missions = missionRepository.findByMissionStatus(
                MissionStatus.AGREED
        );

        assertFalse(missions.isEmpty());
        assertTrue(
                missions.stream().anyMatch(
                        mission -> mission.getId().equals(createdMission.id())
                )
        );
    }
}
