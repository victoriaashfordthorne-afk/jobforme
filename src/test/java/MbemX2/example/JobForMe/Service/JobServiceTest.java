package MbemX2.example.JobForMe.Service;




import MbemX2.example.JobForMe.Dto.Job.JobCreateRequestDto;
import MbemX2.example.JobForMe.Dto.Job.JobResponseDto;
import MbemX2.example.JobForMe.Dto.Job.JobUpdateRequestDto;
import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.JobRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.JobCategory;
import MbemX2.example.JobForMe.enums.JobStatus;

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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JobServiceTest {

    @Mock
    private JobRepository jobRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private MbemX2.example.JobForMe.Repository.JobApplicationRepository jobApplicationRepository;

    @Mock
    private ApplicationRefundService applicationRefundService;

    @InjectMocks
    private JobService jobService;

    private User createCustomer(Long id) {
        User customer = User.createCustomer(
                "John Mbarga",
                "+237674140178",
                "john@example.com"
        );

        ReflectionTestUtils.setField(customer, "id", id);

        return customer;
    }

    private Job createJob(User customer) {
        return Job.create(
                customer,
                "Repair a leaking kitchen pipe",
                "The kitchen pipe is leaking and needs repair.",
                JobCategory.values()[0],
                "Bonamoussadi",
                LocalDate.now().plusDays(7),
                new BigDecimal("50000")
        );
    }

    private JobCreateRequestDto createRequest() {
        return new JobCreateRequestDto(
                "Repair a leaking kitchen pipe",
                "The kitchen pipe is leaking and needs repair.",
                JobCategory.values()[0],
                "Bonamoussadi",
                LocalDate.now().plusDays(7),
                new BigDecimal("50000")
        );
    }

    private JobUpdateRequestDto updateRequest() {
        return new JobUpdateRequestDto(
                "Repair a bathroom pipe",
                "Repair the leaking bathroom pipe.",
                JobCategory.values()[0],
                "Bonapriso",
                LocalDate.now().plusDays(10),
                new BigDecimal("60000")
        );
    }

    // CREATE JOB TESTS

    @Test
    void createJob_shouldCreateJobSuccessfully() {

        User customer = createCustomer(1L);

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(customer));

        when(jobRepository.save(any(Job.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        JobResponseDto response = jobService.createJob(
                1L,
                createRequest()
        );

        assertNotNull(response);
        assertEquals("Repair a leaking kitchen pipe", response.title());
        assertEquals(JobStatus.ACTIVE, response.status());
        assertEquals(new BigDecimal("50000"), response.budget());

        verify(userRepository).findById(1L);
        verify(jobRepository).save(any(Job.class));
    }

    @Test
    void createJob_shouldThrowExceptionWhenCustomerDoesNotExist() {

        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> jobService.createJob(99L, createRequest())
        );

        verify(jobRepository, never()).save(any(Job.class));
    }

    // GET JOB TESTS

    @Test
    void getJobById_shouldReturnActiveJob() {

        User customer = createCustomer(1L);
        Job job = createJob(customer);

        when(jobRepository.findById(1L))
                .thenReturn(Optional.of(job));

        JobResponseDto response = jobService.getJobById(1L);

        assertNotNull(response);
        assertEquals("Repair a leaking kitchen pipe", response.title());
        assertEquals(JobStatus.ACTIVE, response.status());

        verify(jobRepository).findById(1L);
    }

    @Test
    void getJobById_shouldThrowExceptionWhenJobDoesNotExist() {

        when(jobRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> jobService.getJobById(99L)
        );
    }

    @Test
    void getJobById_shouldThrowExceptionWhenJobIsNotActive() {

        User customer = createCustomer(1L);
        Job job = createJob(customer);

        job.suspend();

        when(jobRepository.findById(1L))
                .thenReturn(Optional.of(job));

        assertThrows(
                IllegalArgumentException.class,
                () -> jobService.getJobById(1L)
        );
    }

    // GET ALL JOBS TEST

    @Test
    void getAllJobs_shouldReturnActiveJobs() {

        User customer = createCustomer(1L);

        Job firstJob = createJob(customer);
        Job secondJob = createJob(customer);

        when(jobRepository.findByStatus(JobStatus.ACTIVE))
                .thenReturn(List.of(firstJob, secondJob));

        List<JobResponseDto> responses = jobService.getAllJobs();

        assertNotNull(responses);
        assertEquals(2, responses.size());

        verify(jobRepository).findByStatus(JobStatus.ACTIVE);
    }

    // GET CUSTOMER JOBS TEST

    @Test
    void getJobsByCustomer_shouldReturnCustomerJobs() {

        User customer = createCustomer(1L);

        Job job = createJob(customer);

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(customer));

        when(jobRepository.findByCustomer(customer))
                .thenReturn(List.of(job));

        List<JobResponseDto> responses = jobService.getJobsByCustomer(1L);

        assertEquals(1, responses.size());
        assertEquals("Repair a leaking kitchen pipe", responses.get(0).title());

        verify(jobRepository).findByCustomer(customer);
    }

    // UPDATE JOB TESTS

    @Test
    void updateJob_shouldUpdateJobSuccessfullyWhenCustomerIsOwner() {

        User customer = createCustomer(1L);
        Job job = createJob(customer);

        when(jobRepository.findById(10L))
                .thenReturn(Optional.of(job));

        when(jobRepository.save(any(Job.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        JobResponseDto response = jobService.updateJob(
                1L,
                10L,
                updateRequest()
        );

        assertNotNull(response);
        assertEquals("Repair a bathroom pipe", response.title());
        assertEquals("Bonapriso", response.neighborhood());

        verify(jobRepository).save(job);
    }

    @Test
    void updateJob_shouldRejectRequestWhenCustomerIsNotOwner() {

        User owner = createCustomer(1L);
        Job job = createJob(owner);

        when(jobRepository.findById(10L))
                .thenReturn(Optional.of(job));

        assertThrows(
                IllegalArgumentException.class,
                () -> jobService.updateJob(2L, 10L, updateRequest())
        );

        verify(jobRepository, never()).save(any(Job.class));
    }

    // DELETE JOB TESTS

    @Test
    void deleteJob_shouldDeleteJobWhenCustomerIsOwner() {

        User customer = createCustomer(1L);
        Job job = createJob(customer);

        when(jobRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(job));

        jobService.deleteJob(1L, 10L);

        assertEquals(JobStatus.DELETED, job.getStatus());

        verify(jobRepository).save(job);
        verify(applicationRefundService).refundPendingApplications(job);
    }

    @Test
    void deleteJob_shouldRejectRequestWhenCustomerIsNotOwner() {

        User owner = createCustomer(1L);
        Job job = createJob(owner);

        when(jobRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(job));

        assertThrows(
                IllegalArgumentException.class,
                () -> jobService.deleteJob(2L, 10L)
        );

        verify(jobRepository, never()).save(any(Job.class));
        verifyNoInteractions(applicationRefundService);
    }
}

