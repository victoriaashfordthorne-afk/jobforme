package MbemX2.example.JobForMe.integration.job;




import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.JobApplication;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.JobApplicationRepository;
import MbemX2.example.JobForMe.Repository.JobRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.ApplicationStatus;
import MbemX2.example.JobForMe.enums.JobCategory;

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
class JobApplicationRepositoryIntegrationTest {

    @Autowired
    private JobApplicationRepository applicationRepository;

    @Autowired
    private JobRepository jobRepository;

    @Autowired
    private ProviderProfileRepository providerProfileRepository;

    @Autowired
    private UserRepository userRepository;

    private Job job;
    private Job anotherJob;

    private ProviderProfile provider;
    private ProviderProfile anotherProvider;

    @BeforeEach
    void setUp() {
        applicationRepository.deleteAll();
        jobRepository.deleteAll();
        providerProfileRepository.deleteAll();
        userRepository.deleteAll();

        User customer = userRepository.saveAndFlush(
                User.createCustomer(
                        "John Customer",
                        "+237600000021",
                        "john.application@example.com"
                )
        );

        User anotherCustomer = userRepository.saveAndFlush(
                User.createCustomer(
                        "Mary Customer",
                        "+237600000022",
                        "mary.application@example.com"
                )
        );

        User providerUser = userRepository.saveAndFlush(
                User.createCustomer(
                        "Peter Provider",
                        "+237600000023",
                        "peter.application@example.com"
                )
        );

        User anotherProviderUser = userRepository.saveAndFlush(
                User.createCustomer(
                        "Paul Provider",
                        "+237600000024",
                        "paul.application@example.com"
                )
        );

        provider = providerProfileRepository.saveAndFlush(
                ProviderProfile.create(
                        providerUser,
                        "Bonamoussadi",
                        Set.of("PLUMBING", "ELECTRICITY")
                )
        );

        anotherProvider = providerProfileRepository.saveAndFlush(
                ProviderProfile.create(
                        anotherProviderUser,
                        "Akwa",
                        Set.of("PAINTING", "MASONRY")
                )
        );

        job = jobRepository.saveAndFlush(
                Job.create(
                        customer,
                        "Repair leaking pipe",
                        "Repair a leaking kitchen pipe.",
                        JobCategory.PLUMBING,
                        "Bonamoussadi",
                        LocalDate.now().plusDays(5),
                        new BigDecimal("50000.00")
                )
        );

        anotherJob = jobRepository.saveAndFlush(
                Job.create(
                        anotherCustomer,
                        "Paint a house",
                        "Paint the interior of a house.",
                        JobCategory.PAINTING,
                        "Akwa",
                        LocalDate.now().plusDays(7),
                        new BigDecimal("80000.00")
                )
        );
    }

    private JobApplication createApplication(
            Job targetJob,
            ProviderProfile targetProvider,
            String message
    ) {
        return applicationRepository.saveAndFlush(
                JobApplication.create(
                        targetJob,
                        targetProvider,
                        message,
                        1
                )
        );
    }

    @Test
    void shouldFindApplicationsByJob() {
        createApplication(job, provider, "I can repair the pipe.");
        createApplication(job, anotherProvider, "I have plumbing experience.");
        createApplication(anotherJob, provider, "I can paint the house.");

        List<JobApplication> applications =
                applicationRepository.findByJob(job);

        assertEquals(2, applications.size());

        assertTrue(applications.stream().allMatch(
                application -> application.getJob().getId()
                        .equals(job.getId())
        ));
    }

    @Test
    void shouldFindApplicationsByProviderProfile() {
        createApplication(job, provider, "I can repair the pipe.");
        createApplication(anotherJob, provider, "I can paint the house.");
        createApplication(job, anotherProvider, "I have experience.");

        List<JobApplication> applications =
                applicationRepository.findByProviderProfile(provider);

        assertEquals(2, applications.size());

        assertTrue(applications.stream().allMatch(
                application -> application.getProviderProfile().getId()
                        .equals(provider.getId())
        ));
    }

    @Test
    void shouldFindApplicationsByJobAndStatus() {
        JobApplication pending = createApplication(
                job,
                provider,
                "I can repair the pipe."
        );

        JobApplication accepted = createApplication(
                job,
                anotherProvider,
                "I have plumbing experience."
        );

        accepted.accept();
        applicationRepository.saveAndFlush(accepted);

        List<JobApplication> applications =
                applicationRepository.findByJobAndStatus(
                        job,
                        ApplicationStatus.PENDING
                );

        assertEquals(1, applications.size());
        assertEquals(pending.getId(), applications.get(0).getId());
        assertEquals(
                ApplicationStatus.PENDING,
                applications.get(0).getStatus()
        );
    }

    @Test
    void shouldReturnTrueWhenJobAndProviderApplicationExists() {
        createApplication(job, provider, "I can repair the pipe.");

        boolean exists =
                applicationRepository.existsByJobAndProviderProfile(
                        job,
                        provider
                );

        assertTrue(exists);
    }

    @Test
    void shouldReturnFalseWhenJobAndProviderApplicationDoesNotExist() {
        boolean exists =
                applicationRepository.existsByJobAndProviderProfile(
                        job,
                        provider
                );

        assertFalse(exists);
    }

    @Test
    void shouldCountApplicationsByJob() {
        createApplication(job, provider, "First application.");
        createApplication(job, anotherProvider, "Second application.");
        createApplication(anotherJob, provider, "Third application.");

        long count = applicationRepository.countByJob(job);

        assertEquals(2, count);
    }

    @Test
    void shouldCountApplicationsByJobAndStatus() {
        createApplication(job, provider, "Pending application.");

        JobApplication accepted = createApplication(
                job,
                anotherProvider,
                "Accepted application."
        );

        accepted.accept();
        applicationRepository.saveAndFlush(accepted);

        long pendingCount =
                applicationRepository.countByJobAndStatus(
                        job,
                        ApplicationStatus.PENDING
                );

        long acceptedCount =
                applicationRepository.countByJobAndStatus(
                        job,
                        ApplicationStatus.ACCEPTED
                );

        assertEquals(1, pendingCount);
        assertEquals(1, acceptedCount);
    }
}

