package MbemX2.example.JobForMe.Service;




import MbemX2.example.JobForMe.Dto.Job.JobApplicationRequestDto;
import MbemX2.example.JobForMe.Dto.Job.JobApplicationResponseDto;
import MbemX2.example.JobForMe.Entity.*;
import MbemX2.example.JobForMe.Repository.*;
import MbemX2.example.JobForMe.enums.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobApplicationServiceTest {

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private JobRepository jobRepository;

    @Mock
    private ProviderProfileRepository providerProfileRepository;

    @Mock
    private CreditTransactionRepository creditTransactionRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private JobApplicationService jobApplicationService;

    private User customer;
    private User providerUser;
    private Job job;
    private ProviderProfile providerProfile;
    private JobApplication application;

    @BeforeEach
    void setUp() {

        customer = User.createCustomer(
                "Customer One",
                "+237670000001",
                "customer@example.com"
        );

        providerUser = User.createCustomer(
                "Provider One",
                "+237670000002",
                "provider@example.com"
        );

        ReflectionTestUtils.setField(customer, "id", 1L);
        ReflectionTestUtils.setField(providerUser, "id", 2L);

        job = Job.create(
                customer,
                "Repair a leaking pipe",
                "I need someone to repair a leaking kitchen pipe.",
                JobCategory.PLUMBING,
                "Bonamoussadi",
                LocalDate.of(2026, 12, 1),
                new BigDecimal("50000.00")
        );

        ReflectionTestUtils.setField(job, "id", 10L);

        providerProfile = ProviderProfile.create(
                providerUser,
                "Bonamoussadi",
                Set.of("PLUMBING")
        );

        ReflectionTestUtils.setField(providerProfile, "id", 20L);
        ReflectionTestUtils.setField(
                providerProfile, "providerStatus", ProviderStatus.ACTIVE
        );
        providerProfile.addCredits(5);

        application = JobApplication.create(
                job,
                providerProfile,
                "I have five years of plumbing experience.",
                1
        );

        ReflectionTestUtils.setField(application, "id", 30L);
    }

    // ==========================================
    // APPLY FOR JOB
    // ==========================================

    @Test
    void applyForJob_shouldApplySuccessfullyAndDeductOneCredit() {

        JobApplicationRequestDto request =
                new JobApplicationRequestDto(
                        "I have five years of plumbing experience."
                );

        when(jobRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(job));

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(providerUser));

        when(providerProfileRepository.findByUserForUpdate(providerUser))
                .thenReturn(Optional.of(providerProfile));

        when(jobApplicationRepository.existsByJobAndProviderProfile(
                job, providerProfile
        )).thenReturn(false);

        when(jobApplicationRepository.save(any(JobApplication.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        JobApplicationResponseDto response =
                jobApplicationService.applyForJob(10L, 2L, request);

        assertNotNull(response);
        assertEquals("I have five years of plumbing experience.",
                response.message());
        assertEquals(ApplicationStatus.PENDING, response.status());

        assertEquals(4, providerProfile.getCreditsBalance());

        verify(creditTransactionRepository).save(any(CreditTransaction.class));
        verify(jobApplicationRepository).save(any(JobApplication.class));
    }

    @Test
    void applyForJob_shouldThrowExceptionWhenJobDoesNotExist() {

        when(jobRepository.findByIdForUpdate(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> jobApplicationService.applyForJob(
                        99L, 2L, new JobApplicationRequestDto("Test")
                )
        );

        verify(userRepository, never()).findById(any());
    }

    @Test
    void applyForJob_shouldRejectInactiveJob() {

        job.suspend();

        when(jobRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(job));

        assertThrows(
                IllegalStateException.class,
                () -> jobApplicationService.applyForJob(
                        10L, 2L, new JobApplicationRequestDto("Test")
                )
        );

        verify(userRepository, never()).findById(any());
    }

    @Test
    void applyForJob_shouldRejectMissingProviderUser() {

        when(jobRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(job));

        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> jobApplicationService.applyForJob(
                        10L, 99L, new JobApplicationRequestDto("Test")
                )
        );
    }

    @Test
    void applyForJob_shouldRejectMissingProviderProfile() {

        when(jobRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(job));

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(providerUser));

        when(providerProfileRepository.findByUserForUpdate(providerUser))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> jobApplicationService.applyForJob(
                        10L, 2L, new JobApplicationRequestDto("Test")
                )
        );
    }

    @Test
    void applyForJob_shouldRejectInactiveProviderProfile() {

        ReflectionTestUtils.setField(
                providerProfile, "providerStatus", ProviderStatus.SUSPENDED
        );

        when(jobRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(job));

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(providerUser));

        when(providerProfileRepository.findByUserForUpdate(providerUser))
                .thenReturn(Optional.of(providerProfile));

        assertThrows(
                IllegalStateException.class,
                () -> jobApplicationService.applyForJob(
                        10L, 2L, new JobApplicationRequestDto("Test")
                )
        );
    }

    @Test
    void applyForJob_shouldRejectApplicationForOwnJob() {

        when(jobRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(job));

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(customer));

        when(providerProfileRepository.findByUserForUpdate(customer))
                .thenReturn(Optional.of(
                        ProviderProfile.create(
                                customer, "Bonamoussadi", Set.of("PLUMBING")
                        )
                ));

        ProviderProfile customerProfile =
                providerProfileRepository.findByUserForUpdate(customer)
                        .orElseThrow();

        ReflectionTestUtils.setField(
                customerProfile, "providerStatus", ProviderStatus.ACTIVE
        );

        ReflectionTestUtils.setField(customerProfile, "creditsBalance", 5);

        assertThrows(
                IllegalStateException.class,
                () -> jobApplicationService.applyForJob(
                        10L, 1L, new JobApplicationRequestDto("Test")
                )
        );
    }

    @Test
    void applyForJob_shouldRejectDuplicateApplication() {

        when(jobRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(job));

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(providerUser));

        when(providerProfileRepository.findByUserForUpdate(providerUser))
                .thenReturn(Optional.of(providerProfile));

        when(jobApplicationRepository.existsByJobAndProviderProfile(
                job, providerProfile
        )).thenReturn(true);

        assertThrows(
                IllegalStateException.class,
                () -> jobApplicationService.applyForJob(
                        10L, 2L, new JobApplicationRequestDto("Test")
                )
        );

        verify(creditTransactionRepository, never())
                .save(any(CreditTransaction.class));
    }

    @Test
    void applyForJob_shouldRejectWhenCreditsAreInsufficient() {

        ReflectionTestUtils.setField(providerProfile, "creditsBalance", 0);

        when(jobRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(job));

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(providerUser));

        when(providerProfileRepository.findByUserForUpdate(providerUser))
                .thenReturn(Optional.of(providerProfile));

        when(jobApplicationRepository.existsByJobAndProviderProfile(
                job, providerProfile
        )).thenReturn(false);

        assertThrows(
                IllegalStateException.class,
                () -> jobApplicationService.applyForJob(
                        10L, 2L, new JobApplicationRequestDto("Test")
                )
        );

        verify(creditTransactionRepository, never())
                .save(any(CreditTransaction.class));

        verify(jobApplicationRepository, never())
                .save(any(JobApplication.class));
    }

    @Test
    void applyForJob_shouldRejectANegativeBalanceAfterARefundWithAClearMessage() {

        // Step 4: a completed refund may leave the balance negative.
        ReflectionTestUtils.setField(providerProfile, "creditsBalance", -3);

        when(jobRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(job));

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(providerUser));

        when(providerProfileRepository.findByUserForUpdate(providerUser))
                .thenReturn(Optional.of(providerProfile));

        when(jobApplicationRepository.existsByJobAndProviderProfile(
                job, providerProfile
        )).thenReturn(false);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> jobApplicationService.applyForJob(
                        10L, 2L, new JobApplicationRequestDto("Test")
                )
        );

        assertEquals(
                "Your credit balance is -3 after a completed refund. Buy credits to restore it before applying.",
                exception.getMessage()
        );
        assertEquals(-3, providerProfile.getCreditsBalance());

        verify(creditTransactionRepository, never())
                .save(any(CreditTransaction.class));

        verify(jobApplicationRepository, never())
                .save(any(JobApplication.class));
    }

    // ==========================================
    // GET APPLICATIONS BY JOB
    // ==========================================

    @Test
    void getApplicationsByJob_shouldReturnApplicationsForOwner() {

        when(jobRepository.findById(10L))
                .thenReturn(Optional.of(job));

        when(jobApplicationRepository.findByJob(job))
                .thenReturn(List.of(application));

        List<JobApplicationResponseDto> response =
                jobApplicationService.getApplicationsByJob(10L, 1L);

        assertEquals(1, response.size());
        assertEquals(ApplicationStatus.PENDING, response.get(0).status());
    }

    @Test
    void getApplicationsByJob_shouldRejectAnotherCustomer() {

        when(jobRepository.findById(10L))
                .thenReturn(Optional.of(job));

        assertThrows(
                IllegalArgumentException.class,
                () -> jobApplicationService.getApplicationsByJob(10L, 99L)
        );

        verify(jobApplicationRepository, never()).findByJob(any(Job.class));
    }

    // ==========================================
    // GET APPLICATIONS BY PROVIDER
    // ==========================================

    @Test
    void getApplicationsByProvider_shouldReturnProviderApplications() {

        when(userRepository.findById(2L))
                .thenReturn(Optional.of(providerUser));

        when(providerProfileRepository.findByUser(providerUser))
                .thenReturn(Optional.of(providerProfile));

        when(jobApplicationRepository.findByProviderProfile(providerProfile))
                .thenReturn(List.of(application));

        List<JobApplicationResponseDto> response =
                jobApplicationService.getApplicationsByProvider(2L);

        assertEquals(1, response.size());
        assertEquals("I have five years of plumbing experience.",
                response.get(0).message());
    }

    // ==========================================
    // ACCEPT APPLICATION
    // ==========================================

    @Test
    void acceptApplication_shouldAcceptAndFillJob() {

        when(jobApplicationRepository.findById(30L))
                .thenReturn(Optional.of(application));

        when(jobRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(job));

        when(jobApplicationRepository.countByJobAndStatus(
                job, ApplicationStatus.ACCEPTED
        )).thenReturn(0L);

        when(jobApplicationRepository.findByJobAndStatus(
                job, ApplicationStatus.PENDING
        )).thenReturn(List.of(application));

        when(jobApplicationRepository.save(any(JobApplication.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        JobApplicationResponseDto response =
                jobApplicationService.acceptApplication(1L, 30L);

        assertEquals(ApplicationStatus.ACCEPTED, response.status());
        assertEquals(JobStatus.FILLED, job.getStatus());

        verify(jobRepository).save(job);
        verify(jobApplicationRepository).save(application);
    }

    @Test
    void acceptApplication_shouldRejectAnotherCustomer() {

        when(jobApplicationRepository.findById(30L))
                .thenReturn(Optional.of(application));

        when(jobRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(job));

        assertThrows(
                IllegalArgumentException.class,
                () -> jobApplicationService.acceptApplication(99L, 30L)
        );

        verify(jobRepository, never()).save(any(Job.class));
    }

    @Test
    void acceptApplication_shouldRejectWhenAnotherApplicationIsAlreadyAccepted() {

        when(jobApplicationRepository.findById(30L))
                .thenReturn(Optional.of(application));

        when(jobRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(job));

        when(jobApplicationRepository.countByJobAndStatus(
                job, ApplicationStatus.ACCEPTED
        )).thenReturn(1L);

        assertThrows(
                IllegalStateException.class,
                () -> jobApplicationService.acceptApplication(1L, 30L)
        );
    }

    // ==========================================
    // REJECT APPLICATION
    // ==========================================

    @Test
    void rejectApplication_shouldRejectPendingApplication() {

        when(jobApplicationRepository.findById(30L))
                .thenReturn(Optional.of(application));

        when(jobApplicationRepository.save(any(JobApplication.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        JobApplicationResponseDto response =
                jobApplicationService.rejectApplication(1L, 30L);

        assertEquals(ApplicationStatus.REJECTED, response.status());

        verify(jobApplicationRepository).save(application);
    }

    // ==========================================
    // WITHDRAW APPLICATION
    // ==========================================

    @Test
    void withdrawApplication_shouldWithdrawOwnApplication() {

        when(jobApplicationRepository.findById(30L))
                .thenReturn(Optional.of(application));

        when(jobApplicationRepository.save(any(JobApplication.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        JobApplicationResponseDto response =
                jobApplicationService.withdrawApplication(2L, 30L);

        assertEquals(ApplicationStatus.WITHDRAWN, response.status());

        verify(jobApplicationRepository).save(application);
    }

    @Test
    void withdrawApplication_shouldRejectAnotherProvider() {

        when(jobApplicationRepository.findById(30L))
                .thenReturn(Optional.of(application));

        assertThrows(
                IllegalArgumentException.class,
                () -> jobApplicationService.withdrawApplication(99L, 30L)
        );

        verify(jobApplicationRepository, never())
                .save(any(JobApplication.class));
    }

    // ==========================================
    // APPLICATION NOT FOUND
    // ==========================================

    @Test
    void rejectApplication_shouldThrowWhenApplicationDoesNotExist() {

        when(jobApplicationRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> jobApplicationService.rejectApplication(1L, 99L)
        );
    }
}
