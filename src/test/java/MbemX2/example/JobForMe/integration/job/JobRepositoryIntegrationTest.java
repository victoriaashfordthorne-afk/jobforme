package MbemX2.example.JobForMe.integration.job;



import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.JobRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class JobRepositoryIntegrationTest {

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private UserRepository userRepository;

    private User customer;
    private User anotherCustomer;

    private Job activeJob;
    private Job suspendedJob;
    private Job anotherCustomerJob;

    @BeforeEach
    void setUp() {

        jobRepository.deleteAll();
        userRepository.deleteAll();

        customer = userRepository.save(
                User.createCustomer(
                        "John Customer",
                        "+237690000001",
                        "john.customer@example.com"
                )
        );

        anotherCustomer = userRepository.save(
                User.createCustomer(
                        "Mary Customer",
                        "+237690000002",
                        "mary.customer@example.com"
                )
        );

        activeJob = jobRepository.save(
                Job.create(
                        customer,
                        "Repair leaking pipe",
                        "I need a plumber to repair a leaking pipe.",
                        JobCategory.PLUMBING,
                        "Bonamoussadi",
                        LocalDate.now().plusDays(3),
                        new BigDecimal("50000.00")
                )
        );

        suspendedJob = Job.create(
                customer,
                "Install kitchen sink",
                "I need someone to install a kitchen sink.",
                JobCategory.PLUMBING,
                "Bonamoussadi",
                LocalDate.now().plusDays(5),
                new BigDecimal("35000.00")
        );

        suspendedJob.suspend();
        suspendedJob = jobRepository.save(suspendedJob);

        anotherCustomerJob = jobRepository.save(
                Job.create(
                        anotherCustomer,
                        "Repair electrical equipment",
                        "I need help repairing electrical equipment.",
                        JobCategory.PLUMBING,
                        "Akwa",
                        LocalDate.now().plusDays(7),
                        new BigDecimal("60000.00")
                )
        );
    }

    @Test
    void shouldSaveJobSuccessfully() {

        Optional<Job> result = jobRepository.findById(activeJob.getId());

        assertThat(result).isPresent();
        assertThat(result.get().getTitle())
                .isEqualTo("Repair leaking pipe");
        assertThat(result.get().getNeighborhood())
                .isEqualTo("Bonamoussadi");
        assertThat(result.get().getStatus())
                .isEqualTo(JobStatus.ACTIVE);
        assertThat(result.get().getCreatedAt()).isNotNull();
        assertThat(result.get().getExpiresAt()).isNotNull();
    }

    @Test
    void shouldFindJobsByCustomer() {

        List<Job> jobs = jobRepository.findByCustomer(customer);

        assertThat(jobs).hasSize(2);
        assertThat(jobs)
                .extracting(Job::getCustomer)
                .containsOnly(customer);
    }

    @Test
    void shouldFindJobsByCategory() {

        List<Job> jobs = jobRepository.findByCategory(
                JobCategory.PLUMBING
        );

        assertThat(jobs).hasSize(3);
        assertThat(jobs)
                .extracting(Job::getCategory)
                .containsOnly(JobCategory.PLUMBING);
    }

    @Test
    void shouldFindJobsByStatus() {

        List<Job> activeJobs = jobRepository.findByStatus(
                JobStatus.ACTIVE
        );

        List<Job> suspendedJobs = jobRepository.findByStatus(
                JobStatus.SUSPENDED
        );

        assertThat(activeJobs).hasSize(2);
        assertThat(suspendedJobs).hasSize(1);
        assertThat(suspendedJobs.get(0).getStatus())
                .isEqualTo(JobStatus.SUSPENDED);
    }

    @Test
    void shouldFindJobsByNeighborhoodIgnoringCase() {

        List<Job> jobs = jobRepository.findByNeighborhoodIgnoreCase(
                "BONAMOUSSADI"
        );

        assertThat(jobs).hasSize(2);
        assertThat(jobs)
                .extracting(Job::getNeighborhood)
                .containsOnly("Bonamoussadi");
    }

    @Test
    void shouldFindJobsByCustomerAndStatus() {

        List<Job> jobs = jobRepository.findByCustomerAndStatus(
                customer,
                JobStatus.ACTIVE
        );

        assertThat(jobs).hasSize(1);
        assertThat(jobs.get(0).getId())
                .isEqualTo(activeJob.getId());
    }

    @Test
    void shouldFindJobByIdForUpdate() {

        Optional<Job> result = jobRepository.findByIdForUpdate(
                activeJob.getId()
        );

        assertThat(result).isPresent();
        assertThat(result.get().getId())
                .isEqualTo(activeJob.getId());
        assertThat(result.get().getTitle())
                .isEqualTo("Repair leaking pipe");
    }
}
