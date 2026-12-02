package MbemX2.example.JobForMe.integration.job;

import MbemX2.example.JobForMe.Dto.Job.JobApplicationRequestDto;
import MbemX2.example.JobForMe.Dto.Job.JobApplicationResponseDto;
import MbemX2.example.JobForMe.Entity.AdminAuditLog;
import MbemX2.example.JobForMe.Entity.CreditTransaction;
import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.JobApplication;
import MbemX2.example.JobForMe.Entity.Notification;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.AdminAuditLogRepository;
import MbemX2.example.JobForMe.Repository.CreditTransactionRepository;
import MbemX2.example.JobForMe.Repository.JobApplicationRepository;
import MbemX2.example.JobForMe.Repository.JobRepository;
import MbemX2.example.JobForMe.Repository.NotificationRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Service.AdminService;
import MbemX2.example.JobForMe.Service.JobApplicationService;
import MbemX2.example.JobForMe.Service.JobService;
import MbemX2.example.JobForMe.Service.NotificationMessages;
import MbemX2.example.JobForMe.enums.ApplicationStatus;
import MbemX2.example.JobForMe.enums.JobCategory;
import MbemX2.example.JobForMe.enums.JobStatus;
import MbemX2.example.JobForMe.enums.RoleName;
import MbemX2.example.JobForMe.enums.TransactionType;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Step 5: removing a job gives back the credits of its pending applications, once, through the
 * real services and the in-memory test database. Each test is rolled back.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class JobRemovalRefundIntegrationTest {

    private static final String IP = "127.0.0.1";

    @Autowired private JobService jobService;
    @Autowired private AdminService adminService;
    @Autowired private JobApplicationService jobApplicationService;
    @Autowired private UserRepository userRepository;
    @Autowired private ProviderProfileRepository providerProfileRepository;
    @Autowired private JobRepository jobRepository;
    @Autowired private JobApplicationRepository jobApplicationRepository;
    @Autowired private CreditTransactionRepository creditTransactionRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private AdminAuditLogRepository adminAuditLogRepository;

    private User admin;
    private User customer;
    private User providerA;
    private User providerB;
    private ProviderProfile profileA;
    private ProviderProfile profileB;
    private Job job;

    @BeforeEach
    void setUp() {
        admin = User.createCustomer("Removal Admin", "+237690500001", "removal.admin@example.com");
        admin.grantAdministratorRole();
        admin = userRepository.save(admin);

        customer = userRepository.save(
                User.createCustomer("Removal Customer", "+237690500002", "removal.customer@example.com"));

        providerA = provider("Provider A", "+237690500003", "removal.a@example.com");
        providerB = provider("Provider B", "+237690500004", "removal.b@example.com");
        profileA = profile(providerA);
        profileB = profile(providerB);

        job = jobRepository.save(Job.create(customer, "Réparer l’évier", "Fuite sous l’évier.",
                JobCategory.PLUMBING, "Akwa", null, new BigDecimal("10000")));
    }

    private User provider(String name, String phone, String email) {
        User user = User.createCustomer(name, phone, email);
        user.grantServiceProviderRole();
        user.updateProfilePhoto("https://example.com/photo.jpg");
        return userRepository.save(user);
    }

    private ProviderProfile profile(User user) {
        ProviderProfile profile = ProviderProfile.create(user, "Akwa", Set.of("PLUMBING"));
        profile.activate();
        ReflectionTestUtils.setField(profile, "creditsBalance", 5);
        return providerProfileRepository.save(profile);
    }

    private JobApplicationResponseDto apply(User provider) {
        return jobApplicationService.applyForJob(job.getId(), provider.getId(), new JobApplicationRequestDto("Disponible."));
    }

    private int balance(ProviderProfile profile) {
        return providerProfileRepository.findById(profile.getId()).orElseThrow().getCreditsBalance();
    }

    private List<CreditTransaction> ledger(Long applicationId, TransactionType type) {
        return creditTransactionRepository.findAll().stream()
                .filter(t -> t.getJobApplication() != null && t.getJobApplication().getId().equals(applicationId))
                .filter(t -> t.getTransactionType() == type)
                .toList();
    }

    @Test
    void applyingLinksTheDebitToTheApplicationAndNotifiesTheCustomer() {
        JobApplicationResponseDto application = apply(providerA);

        assertEquals(4, balance(profileA));
        assertEquals(1, ledger(application.id(), TransactionType.JOB_APPLICATION).size());

        Notification notice = notificationRepository.findAll().stream()
                .filter(n -> n.getUser().getId().equals(customer.getId()))
                .findFirst().orElseThrow();
        assertEquals(NotificationMessages.APPLICATION_RECEIVED, notice.getMessageKey());
        assertTrue(notice.getMessage().contains("Provider A"));
    }

    @Test
    void customerDeletionRefundsEveryPendingApplicationOnce() {
        JobApplicationResponseDto first = apply(providerA);
        JobApplicationResponseDto second = apply(providerB);

        jobService.deleteJob(customer.getId(), job.getId());

        assertEquals(JobStatus.DELETED, jobRepository.findById(job.getId()).orElseThrow().getStatus());
        assertEquals(5, balance(profileA));
        assertEquals(5, balance(profileB));

        for (JobApplicationResponseDto application : List.of(first, second)) {
            assertEquals(ApplicationStatus.CLOSED,
                    jobApplicationRepository.findById(application.id()).orElseThrow().getStatus());

            List<CreditTransaction> refunds = ledger(application.id(), TransactionType.REFUND);
            assertEquals(1, refunds.size());
            assertEquals(1, refunds.get(0).getCreditAmount());
            assertEquals(5, refunds.get(0).getBalanceAfter());
        }

        long refundNotices = notificationRepository.findAll().stream()
                .filter(n -> NotificationMessages.APPLICATION_REFUNDED.equals(n.getMessageKey()))
                .count();
        assertEquals(2, refundNotices);
    }

    @Test
    void aDeletedJobCannotBeDeletedAgainSoNoSecondRefund() {
        apply(providerA);
        jobService.deleteJob(customer.getId(), job.getId());

        IllegalStateException again = assertThrows(IllegalStateException.class,
                () -> jobService.deleteJob(customer.getId(), job.getId()));
        assertEquals("Job is already deleted.", again.getMessage());
        assertEquals(5, balance(profileA));
    }

    @Test
    void withdrawnAndRejectedApplicationsAreNotRefunded() {
        JobApplicationResponseDto withdrawn = apply(providerA);
        JobApplicationResponseDto rejected = apply(providerB);
        jobApplicationService.withdrawApplication(providerA.getId(), withdrawn.id());
        jobApplicationService.rejectApplication(customer.getId(), rejected.id());

        jobService.deleteJob(customer.getId(), job.getId());

        assertEquals(4, balance(profileA));
        assertEquals(4, balance(profileB));
        assertTrue(ledger(withdrawn.id(), TransactionType.REFUND).isEmpty());
        assertTrue(ledger(rejected.id(), TransactionType.REFUND).isEmpty());
    }

    @Test
    void aJobWithAnAcceptedProviderCannotBeDeleted() {
        JobApplicationResponseDto accepted = apply(providerA);
        apply(providerB);
        jobApplicationService.acceptApplication(customer.getId(), accepted.id());

        IllegalStateException conflict = assertThrows(IllegalStateException.class,
                () -> jobService.deleteJob(customer.getId(), job.getId()));
        assertEquals("This job has an accepted provider and cannot be deleted.", conflict.getMessage());

        assertThrows(IllegalStateException.class,
                () -> adminService.deleteJob(admin.getId(), job.getId(), "Fraude.", IP));
        assertEquals(4, balance(profileB));
    }

    @Test
    void anotherCustomerCannotDeleteTheJob() {
        apply(providerA);

        assertThrows(IllegalArgumentException.class,
                () -> jobService.deleteJob(providerB.getId(), job.getId()));
        assertEquals(JobStatus.ACTIVE, jobRepository.findById(job.getId()).orElseThrow().getStatus());
        assertEquals(4, balance(profileA));
    }

    @Test
    void administratorDeletionRefundsAndIsAudited() {
        apply(providerA);
        apply(providerB);

        var response = adminService.deleteJob(admin.getId(), job.getId(), "  Offre frauduleuse.  ", IP);

        assertEquals(JobStatus.DELETED, response.status());
        assertEquals(5, balance(profileA));
        assertEquals(5, balance(profileB));

        AdminAuditLog audit = adminAuditLogRepository.findAll().stream()
                .filter(log -> "DELETE_JOB".equals(log.getAction()))
                .findFirst().orElseThrow();
        assertEquals(job.getId(), audit.getTargetId());
        assertTrue(audit.getDescription().contains("refunded: 2"));
        assertTrue(audit.getDescription().contains("Offre frauduleuse."));
    }

    @Test
    void administratorDeletionNeedsAReasonAndAnAdministrator() {
        assertThrows(IllegalArgumentException.class,
                () -> adminService.deleteJob(admin.getId(), job.getId(), " ", IP));
        assertThrows(RuntimeException.class,
                () -> adminService.deleteJob(customer.getId(), job.getId(), "Fraude.", IP));
        assertEquals(JobStatus.ACTIVE, jobRepository.findById(job.getId()).orElseThrow().getStatus());
    }

    @Test
    void adminSuspensionDoesNotRefund() {
        apply(providerA);

        adminService.suspendJob(admin.getId(), job.getId(), "Vérification.", IP);

        assertEquals(4, balance(profileA));
    }

    @Test
    void theDatabaseAllowsOnlyOneRefundPerApplication() {
        JobApplicationResponseDto application = apply(providerA);
        JobApplication entity = jobApplicationRepository.findById(application.id()).orElseThrow();
        ProviderProfile profile = providerProfileRepository.findById(profileA.getId()).orElseThrow();

        creditTransactionRepository.saveAndFlush(CreditTransaction.createForApplication(
                profile, entity, TransactionType.REFUND, 1, 5, "first"));

        assertThrows(DataIntegrityViolationException.class, () ->
                creditTransactionRepository.saveAndFlush(CreditTransaction.createForApplication(
                        profile, entity, TransactionType.REFUND, 1, 6, "second")));
    }
}
