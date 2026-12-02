package MbemX2.example.JobForMe.Service;




import MbemX2.example.JobForMe.Dto.Mission.MissionResponseDto;
import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.JobApplication;
import MbemX2.example.JobForMe.Entity.Mission;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.JobApplicationRepository;
import MbemX2.example.JobForMe.Repository.MissionRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.ApplicationStatus;
import MbemX2.example.JobForMe.enums.MissionStatus;

import jakarta.persistence.EntityNotFoundException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MissionServiceTest {

    @Mock
    private MissionRepository missionRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private MissionService missionService;

    private JobApplication application;
    private Mission mission;

    private Job job;
    private ProviderProfile providerProfile;

    private User customer;
    private User provider;
    private User outsider;

    @BeforeEach
    void setUp() {

        customer = User.createCustomer(
                "John Customer",
                "+237600000001",
                "customer@example.com"
        );

        provider = User.createCustomer(
                "Peter Provider",
                "+237600000002",
                "provider@example.com"
        );

        outsider = User.createCustomer(
                "Outside User",
                "+237600000003",
                "outsider@example.com"
        );

        ReflectionTestUtils.setField(customer, "id", 1L);
        ReflectionTestUtils.setField(provider, "id", 2L);
        ReflectionTestUtils.setField(outsider, "id", 3L);

        job = mock(Job.class);
        providerProfile = mock(ProviderProfile.class);
        application = mock(JobApplication.class);

        lenient().when(application.getId()).thenReturn(20L);

        lenient().when(application.getJob()).thenReturn(job);
        lenient().when(job.getCustomer()).thenReturn(customer);

        lenient().when(application.getProviderProfile())
                .thenReturn(providerProfile);

        lenient().when(providerProfile.getUser()).thenReturn(provider);

        lenient().when(application.getStatus())
                .thenReturn(ApplicationStatus.ACCEPTED);

        mission = Mission.create(application);

        ReflectionTestUtils.setField(mission, "id", 10L);
    }

    // --------------------------------------------------
    // CREATE MISSION
    // --------------------------------------------------

    @Test
    void createMission_shouldCreateMissionFromAcceptedApplication() {

        when(jobApplicationRepository.findById(20L))
                .thenReturn(Optional.of(application));

        when(missionRepository.existsByApplication(application))
                .thenReturn(false);

        when(missionRepository.save(any(Mission.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        MissionResponseDto result =
                missionService.createMission(20L, 1L);

        assertNotNull(result);
        assertEquals(20L, result.applicationId());
        assertEquals(MissionStatus.AGREED, result.missionStatus());

        verify(missionRepository).save(any(Mission.class));
    }

    @Test
    void createMission_shouldThrowExceptionWhenApplicationDoesNotExist() {

        when(jobApplicationRepository.findById(20L))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> missionService.createMission(20L, 1L)
        );

        verify(missionRepository, never()).save(any());
    }

    @Test
    void createMission_shouldRejectAnotherCustomer() {

        when(jobApplicationRepository.findById(20L))
                .thenReturn(Optional.of(application));

        assertThrows(
                IllegalArgumentException.class,
                () -> missionService.createMission(20L, 3L)
        );

        verify(missionRepository, never()).save(any());
    }

    @Test
    void createMission_shouldRejectApplicationThatIsNotAccepted() {

        when(jobApplicationRepository.findById(20L))
                .thenReturn(Optional.of(application));

        when(application.getStatus())
                .thenReturn(ApplicationStatus.PENDING);

        assertThrows(
                IllegalStateException.class,
                () -> missionService.createMission(20L, 1L)
        );

        verify(missionRepository, never()).save(any());
    }

    @Test
    void createMission_shouldRejectDuplicateMission() {

        when(jobApplicationRepository.findById(20L))
                .thenReturn(Optional.of(application));

        when(missionRepository.existsByApplication(application))
                .thenReturn(true);

        assertThrows(
                IllegalStateException.class,
                () -> missionService.createMission(20L, 1L)
        );

        verify(missionRepository, never()).save(any());
    }

    // --------------------------------------------------
    // GET MISSION
    // --------------------------------------------------

    @Test
    void getMissionById_shouldReturnMissionForCustomer() {

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        MissionResponseDto result =
                missionService.getMissionById(10L, 1L);

        assertNotNull(result);
        assertEquals(10L, result.id());
        assertEquals(20L, result.applicationId());
        assertEquals(MissionStatus.AGREED, result.missionStatus());
    }

    @Test
    void getMissionById_shouldReturnMissionForProvider() {

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        MissionResponseDto result =
                missionService.getMissionById(10L, 2L);

        assertNotNull(result);
        assertEquals(10L, result.id());
    }

    @Test
    void getMissionById_shouldRejectUnauthorizedUser() {

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        assertThrows(
                IllegalArgumentException.class,
                () -> missionService.getMissionById(10L, 3L)
        );
    }

    @Test
    void getMissionById_shouldThrowExceptionWhenMissionDoesNotExist() {

        when(missionRepository.findById(10L))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> missionService.getMissionById(10L, 1L)
        );
    }

    // --------------------------------------------------
    // START MISSION
    // --------------------------------------------------

    @Test
    void startMission_shouldStartMissionForCustomer() {

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        MissionResponseDto result =
                missionService.startMission(10L, 1L);

        assertNotNull(result);
        assertEquals(MissionStatus.IN_PROGRESS, result.missionStatus());
        assertNotNull(result.startedAt());
    }

    @Test
    void startMission_shouldStartMissionForProvider() {

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        MissionResponseDto result =
                missionService.startMission(10L, 2L);

        assertEquals(MissionStatus.IN_PROGRESS, result.missionStatus());
    }

    @Test
    void startMission_shouldRejectUnauthorizedUser() {

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        assertThrows(
                IllegalArgumentException.class,
                () -> missionService.startMission(10L, 3L)
        );
    }

    @Test
    void startMission_shouldRejectMissionThatIsAlreadyStarted() {

        mission.start();

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        assertThrows(
                IllegalStateException.class,
                () -> missionService.startMission(10L, 1L)
        );
    }

    // --------------------------------------------------
    // REQUEST CANCELLATION
    // --------------------------------------------------

    @Test
    void requestCancellation_shouldAllowCustomerToRequestCancellation() {

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(customer));

        MissionResponseDto result =
                missionService.requestCancellation(
                        10L,
                        1L,
                        "I cannot continue with this job."
                );

        assertEquals(
                MissionStatus.CANCELLATION_PENDING,
                result.missionStatus()
        );

        assertEquals(
                1L,
                result.cancellationRequestedById()
        );

        assertEquals(
                "I cannot continue with this job.",
                result.cancellationReason()
        );
    }

    @Test
    void requestCancellation_shouldAllowProviderToRequestCancellation() {

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(provider));

        MissionResponseDto result =
                missionService.requestCancellation(
                        10L,
                        2L,
                        "Unexpected circumstances."
                );

        assertEquals(
                MissionStatus.CANCELLATION_PENDING,
                result.missionStatus()
        );
    }

    @Test
    void requestCancellation_shouldRejectUnauthorizedUser() {

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        when(userRepository.findById(3L))
                .thenReturn(Optional.of(outsider));

        assertThrows(
                IllegalArgumentException.class,
                () -> missionService.requestCancellation(
                        10L,
                        3L,
                        "Cancellation reason."
                )
        );
    }

    @Test
    void requestCancellation_shouldThrowExceptionWhenUserDoesNotExist() {

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        when(userRepository.findById(3L))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> missionService.requestCancellation(
                        10L,
                        3L,
                        "Cancellation reason."
                )
        );
    }

    @Test
    void requestCancellation_shouldRejectBlankReason() {

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(customer));

        assertThrows(
                IllegalArgumentException.class,
                () -> missionService.requestCancellation(
                        10L,
                        1L,
                        "   "
                )
        );
    }

    // --------------------------------------------------
    // REVIEW CANCELLATION
    // --------------------------------------------------

    @Test
    void reviewCancellation_shouldAllowOtherParticipantToApprove() {

        mission.requestCancellation(
                customer,
                "Customer requested cancellation."
        );

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(provider));

        MissionResponseDto result =
                missionService.reviewCancellation(
                        10L,
                        2L,
                        true,
                        "Cancellation approved."
                );

        assertEquals(
                MissionStatus.CANCELLED,
                result.missionStatus()
        );

        assertEquals(
                2L,
                result.cancellationReviewedById()
        );

        assertEquals(
                "Cancellation approved.",
                result.cancellationResponse()
        );
    }

    @Test
    void reviewCancellation_shouldAllowOtherParticipantToReject() {

        mission.requestCancellation(
                customer,
                "Customer requested cancellation."
        );

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(provider));

        MissionResponseDto result =
                missionService.reviewCancellation(
                        10L,
                        2L,
                        false,
                        "Cancellation rejected."
                );

        assertEquals(
                MissionStatus.AGREED,
                result.missionStatus()
        );
    }

    @Test
    void reviewCancellation_shouldRejectRequesterReviewingOwnRequest() {

        mission.requestCancellation(
                customer,
                "Customer requested cancellation."
        );

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(customer));

        assertThrows(
                IllegalArgumentException.class,
                () -> missionService.reviewCancellation(
                        10L,
                        1L,
                        true,
                        "Approved."
                )
        );
    }

    @Test
    void reviewCancellation_shouldRejectUnauthorizedReviewer() {

        mission.requestCancellation(
                customer,
                "Customer requested cancellation."
        );

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        when(userRepository.findById(3L))
                .thenReturn(Optional.of(outsider));

        assertThrows(
                IllegalArgumentException.class,
                () -> missionService.reviewCancellation(
                        10L,
                        3L,
                        true,
                        "Approved."
                )
        );
    }

    @Test
    void reviewCancellation_shouldRejectWhenThereIsNoPendingRequest() {

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(provider));

        assertThrows(
                IllegalStateException.class,
                () -> missionService.reviewCancellation(
                        10L,
                        2L,
                        true,
                        "Approved."
                )
        );
    }

    // --------------------------------------------------
    // CONFIRM COMPLETION
    // --------------------------------------------------

    @Test
    void confirmCompletion_shouldRecordCustomerConfirmation() {

        mission.start();

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(customer));

        MissionResponseDto result =
                missionService.confirmCompletion(10L, 1L);

        assertTrue(result.customerConfirmedCompletion());

        assertFalse(result.providerConfirmedCompletion());

        assertEquals(
                MissionStatus.COMPLETION_PENDING,
                result.missionStatus()
        );
    }

    @Test
    void confirmCompletion_shouldRecordProviderConfirmation() {

        mission.start();

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(provider));

        MissionResponseDto result =
                missionService.confirmCompletion(10L, 2L);

        assertTrue(result.providerConfirmedCompletion());

        assertFalse(result.customerConfirmedCompletion());

        assertEquals(
                MissionStatus.COMPLETION_PENDING,
                result.missionStatus()
        );
    }

    @Test
    void confirmCompletion_shouldCompleteMissionAfterBothConfirm() {

        mission.start();

        mission.confirmCompletion(customer);

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(provider));

        MissionResponseDto result =
                missionService.confirmCompletion(10L, 2L);

        assertTrue(result.customerConfirmedCompletion());
        assertTrue(result.providerConfirmedCompletion());

        assertEquals(
                MissionStatus.COMPLETED,
                result.missionStatus()
        );

        assertNotNull(result.completedAt());
    }

    @Test
    void confirmCompletion_shouldRejectUnauthorizedUser() {

        mission.start();

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        when(userRepository.findById(3L))
                .thenReturn(Optional.of(outsider));

        assertThrows(
                IllegalArgumentException.class,
                () -> missionService.confirmCompletion(10L, 3L)
        );
    }

    @Test
    void confirmCompletion_shouldRejectConfirmationWhenMissionIsNotStarted() {

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(customer));

        assertThrows(
                IllegalStateException.class,
                () -> missionService.confirmCompletion(10L, 1L)
        );
    }

    @Test
    void confirmCompletion_shouldThrowExceptionWhenUserDoesNotExist() {

        mission.start();

        when(missionRepository.findById(10L))
                .thenReturn(Optional.of(mission));

        when(userRepository.findById(3L))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> missionService.confirmCompletion(10L, 3L)
        );
    }

}

