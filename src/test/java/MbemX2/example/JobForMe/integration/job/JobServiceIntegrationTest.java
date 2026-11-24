package MbemX2.example.JobForMe.integration.job;





import MbemX2.example.JobForMe.Dto.Job.JobCreateRequestDto;
import MbemX2.example.JobForMe.Dto.Job.JobUpdateRequestDto;
import MbemX2.example.JobForMe.Dto.Job.JobResponseDto;
import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.JobRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Service.JobService;
import MbemX2.example.JobForMe.enums.JobCategory;
import MbemX2.example.JobForMe.enums.JobStatus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class JobServiceIntegrationTest {

    @Autowired
    private JobService jobService;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private UserRepository userRepository;

    private User customer;
    private User anotherCustomer;

    @BeforeEach
    void setUp() {
        jobRepository.deleteAll();
        userRepository.deleteAll();

        customer = userRepository.saveAndFlush(
                User.createCustomer(
                        "John Customer",
                        "+237600000011",
                        "john.job@example.com"
                )
        );

        anotherCustomer = userRepository.saveAndFlush(
                User.createCustomer(
                        "Mary Customer",
                        "+237600000012",
                        "mary.job@example.com"
                )
        );
    }

    private JobCreateRequestDto createRequest() {
        return new JobCreateRequestDto(
                "Repair leaking pipe",
                "I need a plumber to repair a leaking kitchen pipe.",
                JobCategory.PLUMBING,
                "Bonamoussadi",
                LocalDate.now().plusDays(5),
                new BigDecimal("50000.00")
        );
    }

    private JobUpdateRequestDto updateRequest() {
        return new JobUpdateRequestDto(
                "Install new electrical wiring",
                "I need an electrician to install new wiring.",
                JobCategory.ELECTRICITY,
                "Akwa",
                LocalDate.now().plusDays(10),
                new BigDecimal("75000.00")
        );
    }

    private Job createAndSaveJob(User owner) {
        return jobRepository.saveAndFlush(
                Job.create(
                        owner,
                        "Existing plumbing job",
                        "Job description for testing.",
                        JobCategory.PLUMBING,
                        "Bonamoussadi",
                        LocalDate.now().plusDays(5),
                        new BigDecimal("50000.00")
                )
        );
    }

    @Test
    void shouldCreateJobSuccessfully() {
        JobResponseDto response = jobService.createJob(
                customer.getId(),
                createRequest()
        );

        assertNotNull(response);
        assertNotNull(response.id());
        assertEquals("Repair leaking pipe", response.title());
        assertEquals(JobCategory.PLUMBING, response.category());
        assertEquals("Bonamoussadi", response.neighborhood());
        assertEquals(new BigDecimal("50000.00"), response.budget());
        assertEquals(JobStatus.ACTIVE, response.status());

        assertTrue(jobRepository.existsById(response.id()));
    }

    @Test
    void shouldNotCreateJobWhenCustomerDoesNotExist() {
        assertThrows(
                IllegalArgumentException.class,
                () -> jobService.createJob(999999L, createRequest())
        );

        assertEquals(0, jobRepository.count());
    }

    @Test
    void shouldRetrieveActiveJobById() {
        Job savedJob = createAndSaveJob(customer);

        JobResponseDto response = jobService.getJobById(savedJob.getId());

        assertNotNull(response);
        assertEquals(savedJob.getId(), response.id());
        assertEquals("Existing plumbing job", response.title());
        assertEquals(JobStatus.ACTIVE, response.status());
    }

    @Test
    void shouldNotRetrieveNonExistingJob() {
        assertThrows(
                IllegalArgumentException.class,
                () -> jobService.getJobById(999999L)
        );
    }

    @Test
    void shouldNotRetrieveInactiveJob() {
        Job job = createAndSaveJob(customer);

        job.delete();
        jobRepository.saveAndFlush(job);

        assertThrows(
                IllegalArgumentException.class,
                () -> jobService.getJobById(job.getId())
        );
    }

    @Test
    void shouldRetrieveAllActiveJobsOnly() {
        Job activeJob = createAndSaveJob(customer);

        Job deletedJob = Job.create(
                anotherCustomer,
                "Deleted plumbing job",
                "This job is deleted.",
                JobCategory.PLUMBING,
                "Akwa",
                LocalDate.now().plusDays(5),
                new BigDecimal("30000.00")
        );

        deletedJob.delete();
        jobRepository.saveAndFlush(deletedJob);

        List<JobResponseDto> jobs = jobService.getAllJobs();

        assertEquals(1, jobs.size());
        assertEquals(activeJob.getId(), jobs.get(0).id());
        assertEquals(JobStatus.ACTIVE, jobs.get(0).status());
    }

    @Test
    void shouldRetrieveJobsByCustomer() {
        Job firstJob = createAndSaveJob(customer);

        jobRepository.saveAndFlush(
                Job.create(
                        customer,
                        "Second plumbing job",
                        "Another plumbing job.",
                        JobCategory.PLUMBING,
                        "Akwa",
                        LocalDate.now().plusDays(8),
                        new BigDecimal("40000.00")
                )
        );

        jobRepository.saveAndFlush(
                Job.create(
                        anotherCustomer,
                        "Mary's electrical job",
                        "Electrical installation.",
                        JobCategory.ELECTRICITY,
                        "Deido",
                        LocalDate.now().plusDays(9),
                        new BigDecimal("60000.00")
                )
        );

        List<JobResponseDto> jobs = jobService.getJobsByCustomer(
                customer.getId()
        );

        assertEquals(2, jobs.size());

        assertTrue(jobs.stream().anyMatch(
                job -> job.id().equals(firstJob.getId())
        ));

        assertTrue(jobs.stream().allMatch(
                job -> job.customer().id().equals(customer.getId())
        ));
    }

    @Test
    void shouldNotRetrieveJobsForNonExistingCustomer() {
        assertThrows(
                IllegalArgumentException.class,
                () -> jobService.getJobsByCustomer(999999L)
        );
    }

    @Test
    void shouldUpdateJobSuccessfully() {
        Job savedJob = createAndSaveJob(customer);

        JobResponseDto response = jobService.updateJob(
                customer.getId(),
                savedJob.getId(),
                updateRequest()
        );

        assertEquals(savedJob.getId(), response.id());
        assertEquals(
                "Install new electrical wiring",
                response.title()
        );
        assertEquals(JobCategory.ELECTRICITY, response.category());
        assertEquals("Akwa", response.neighborhood());
        assertEquals(new BigDecimal("75000.00"), response.budget());

        Job updatedJob = jobRepository.findById(savedJob.getId())
                .orElseThrow();

        assertEquals(
                "Install new electrical wiring",
                updatedJob.getTitle()
        );
    }

    @Test
    void shouldNotUpdateJobOwnedByAnotherCustomer() {
        Job savedJob = createAndSaveJob(customer);

        assertThrows(
                IllegalArgumentException.class,
                () -> jobService.updateJob(
                        anotherCustomer.getId(),
                        savedJob.getId(),
                        updateRequest()
                )
        );

        Job unchangedJob = jobRepository.findById(savedJob.getId())
                .orElseThrow();

        assertEquals("Existing plumbing job", unchangedJob.getTitle());
    }

    @Test
    void shouldNotUpdateNonExistingJob() {
        assertThrows(
                IllegalArgumentException.class,
                () -> jobService.updateJob(
                        customer.getId(),
                        999999L,
                        updateRequest()
                )
        );
    }

    @Test
    void shouldNotUpdateInactiveJob() {
        Job job = createAndSaveJob(customer);

        job.delete();
        jobRepository.saveAndFlush(job);

        assertThrows(
                IllegalStateException.class,
                () -> jobService.updateJob(
                        customer.getId(),
                        job.getId(),
                        updateRequest()
                )
        );
    }

    @Test
    void shouldDeleteJobSuccessfully() {
        Job savedJob = createAndSaveJob(customer);

        jobService.deleteJob(customer.getId(), savedJob.getId());

        Job deletedJob = jobRepository.findById(savedJob.getId())
                .orElseThrow();

        assertEquals(JobStatus.DELETED, deletedJob.getStatus());
    }

    @Test
    void shouldNotDeleteJobOwnedByAnotherCustomer() {
        Job savedJob = createAndSaveJob(customer);

        assertThrows(
                IllegalArgumentException.class,
                () -> jobService.deleteJob(
                        anotherCustomer.getId(),
                        savedJob.getId()
                )
        );

        Job unchangedJob = jobRepository.findById(savedJob.getId())
                .orElseThrow();

        assertEquals(JobStatus.ACTIVE, unchangedJob.getStatus());
    }

    @Test
    void shouldNotDeleteNonExistingJob() {
        assertThrows(
                IllegalArgumentException.class,
                () -> jobService.deleteJob(
                        customer.getId(),
                        999999L
                )
        );
    }
}

