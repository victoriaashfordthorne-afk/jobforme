package MbemX2.example.JobForMe.integration.refund;

import MbemX2.example.JobForMe.Dto.Admin.CreditAdjustmentRequestDto;
import MbemX2.example.JobForMe.Dto.Job.JobApplicationRequestDto;
import MbemX2.example.JobForMe.Dto.Payment.ConfirmPaymentRequestDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentProofRequestDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentRequestDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentResponseDto;
import MbemX2.example.JobForMe.Dto.Refund.CompleteRefundRequestDto;
import MbemX2.example.JobForMe.Dto.Refund.RefundRequestDto;
import MbemX2.example.JobForMe.Dto.Refund.RefundResponseDto;
import MbemX2.example.JobForMe.Entity.CreditPackage;
import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.CreditPackageRepository;
import MbemX2.example.JobForMe.Repository.JobRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Service.AdminService;
import MbemX2.example.JobForMe.Service.JobApplicationService;
import MbemX2.example.JobForMe.Service.PaymentReviewService;
import MbemX2.example.JobForMe.Service.PaymentService;
import MbemX2.example.JobForMe.Service.RefundService;
import MbemX2.example.JobForMe.enums.JobCategory;
import MbemX2.example.JobForMe.enums.PaymentMethod;
import MbemX2.example.JobForMe.enums.RefundStatus;
import MbemX2.example.JobForMe.enums.RoleName;
import MbemX2.example.JobForMe.integration.payment.TestPaymentSettings;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Simultaneous refund operations in real, committed transactions (no test transaction), so the
 * row locks and unique constraints are exercised as in production. Every test checks that the
 * provider balance equals the sum of the provider's ledger entries. Rows are deleted afterwards
 * (in-memory test database only).
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        TestPaymentSettings.MTN_ACCOUNT_NAME,
        TestPaymentSettings.MTN_ACCOUNT_NUMBER,
        TestPaymentSettings.MTN_INSTRUCTIONS_FR,
        TestPaymentSettings.MTN_INSTRUCTIONS_EN,
        TestPaymentSettings.ORANGE_ACCOUNT_NAME,
        TestPaymentSettings.ORANGE_ACCOUNT_NUMBER
})
class RefundConcurrencyTest {

    private static final String IP = "127.0.0.1";

    @Autowired private PaymentService paymentService;
    @Autowired private PaymentReviewService paymentReviewService;
    @Autowired private RefundService refundService;
    @Autowired private AdminService adminService;
    @Autowired private JobApplicationService jobApplicationService;
    @Autowired private UserRepository userRepository;
    @Autowired private ProviderProfileRepository providerProfileRepository;
    @Autowired private CreditPackageRepository creditPackageRepository;
    @Autowired private JobRepository jobRepository;
    @Autowired private JdbcTemplate jdbc;

    private String unique;
    private User admin;
    private User customer;
    private User providerUser;
    private ProviderProfile profile;
    private CreditPackage tenCredits;
    private PaymentResponseDto payment;

    @BeforeEach
    void setUp() {
        unique = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String digits = String.format("%07d", Math.abs(unique.hashCode() % 10_000_000L));

        User newAdmin = User.createCustomer("Race Admin", "+2376" + digits + "4", "race4.admin." + unique + "@example.com");
        newAdmin.getRoles().add(RoleName.ADMIN);
        admin = userRepository.save(newAdmin);

        customer = userRepository.save(User.createCustomer("Race Customer", "+2376" + digits + "5",
                "race4.customer." + unique + "@example.com"));

        User provider = User.createCustomer("Race Provider", "+2376" + digits + "6",
                "race4.provider." + unique + "@example.com");
        provider.grantServiceProviderRole();
        provider.updateProfilePhoto("https://example.com/photo.jpg");
        providerUser = userRepository.save(provider);

        ProviderProfile newProfile = ProviderProfile.create(providerUser, "Akwa", Set.of("PLUMBING"));
        newProfile.activate();
        profile = providerProfileRepository.save(newProfile);

        tenCredits = creditPackageRepository.save(
                CreditPackage.create("Race Pack " + unique, "Ten credits.", 10, new BigDecimal("5000.00")));

        // A confirmed purchase of 10 credits (each call commits its own transaction).
        PaymentResponseDto created = paymentService.initializePayment(providerUser.getId(),
                new PaymentRequestDto(PaymentMethod.MTN_MOBILE_MONEY, providerUser.getPhoneNumber(), tenCredits.getId()));
        paymentService.submitOperatorTransactionId(providerUser.getId(), created.id(),
                new PaymentProofRequestDto("RACE-RECEIPT-" + unique));
        payment = paymentReviewService.confirm(admin.getId(), created.id(),
                new ConfirmPaymentRequestDto(null, new BigDecimal("5000"), null), IP);
    }

    @AfterEach
    void cleanUp() {
        Long profileId = profile.getId();
        List<Long> userIds = List.of(admin.getId(), customer.getId(), providerUser.getId());
        String users = userIds.stream().map(String::valueOf).reduce((a, b) -> a + "," + b).orElseThrow();

        jdbc.update("DELETE FROM notifications WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM admin_audit_logs WHERE admin_id = ?", admin.getId());
        jdbc.update("DELETE FROM credit_transactions WHERE provider_profile_id = ?", profileId);
        jdbc.update("DELETE FROM refund_requests WHERE provider_profile_id = ?", profileId);
        jdbc.update("DELETE FROM payment_operator_transaction_ids WHERE payment_id IN "
                + "(SELECT id FROM payments WHERE provider_profile_id = ?)", profileId);
        jdbc.update("DELETE FROM payments WHERE provider_profile_id = ?", profileId);
        jdbc.update("DELETE FROM job_applications WHERE provider_profile_id = ?", profileId);
        jdbc.update("DELETE FROM jobs WHERE customer_id = ?", customer.getId());
        jdbc.update("DELETE FROM provider_skills WHERE provider_profile_id = ?", profileId);
        jdbc.update("DELETE FROM provider_profiles WHERE id = ?", profileId);
        jdbc.update("DELETE FROM credit_packages WHERE id = ?", tenCredits.getId());
        jdbc.update("DELETE FROM user_roles WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM users WHERE id IN (" + users + ")");
    }

    // ---------------------------------------------------------------- helpers

    private static List<Object> runTogether(List<Callable<Object>> tasks) throws InterruptedException {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Object>> futures = new ArrayList<>();

        for (Callable<Object> task : tasks) {
            futures.add(pool.submit(() -> {
                start.await();
                return task.call();
            }));
        }

        start.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(90, TimeUnit.SECONDS), "operations did not finish");

        List<Object> outcomes = new ArrayList<>();
        for (Future<Object> future : futures) {
            try {
                outcomes.add(future.get());
            } catch (ExecutionException exception) {
                outcomes.add(exception.getCause());
            }
        }
        return outcomes;
    }

    private RefundResponseDto approvedRefund() {
        RefundResponseDto requested = refundService.requestRefund(providerUser.getId(),
                new RefundRequestDto(payment.id(), "Bought by mistake."));
        return refundService.approveRefund(admin.getId(), requested.id(), "Verified.", IP);
    }

    private Callable<Object> complete(Long refundId, String payoutId) {
        return () -> refundService.completeRefund(admin.getId(), refundId,
                new CompleteRefundRequestDto(payoutId, new BigDecimal("5000.00"), "XAF", null), IP);
    }

    private int balance() {
        return jdbc.queryForObject("SELECT credits_balance FROM provider_profiles WHERE id = ?",
                Integer.class, profile.getId());
    }

    private int ledgerSum() {
        return jdbc.queryForObject(
                "SELECT COALESCE(SUM(credit_amount), 0) FROM credit_transactions WHERE provider_profile_id = ?",
                Integer.class, profile.getId());
    }

    private int refundLedgerEntries() {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM credit_transactions WHERE payment_id = ? AND transaction_type = 'REFUND'",
                Integer.class, payment.id());
    }

    private static long successes(List<Object> outcomes) {
        return outcomes.stream().filter(RefundResponseDto.class::isInstance).count();
    }

    // ---------------------------------------------------------------- tests

    @Test
    void simultaneousCompletionsReverseTheCreditsOnce() throws Exception {
        RefundResponseDto approved = approvedRefund();
        String payoutId = "RACE-PAYOUT-" + unique;

        List<Object> outcomes = runTogether(List.of(
                complete(approved.id(), payoutId), complete(approved.id(), payoutId), complete(approved.id(), payoutId)));

        assertTrue(successes(outcomes) >= 1, "at least one completion must succeed: " + outcomes);
        for (Object outcome : outcomes) {
            if (outcome instanceof RefundResponseDto response) {
                assertEquals(RefundStatus.COMPLETED, response.status());
            }
        }

        assertEquals(1, refundLedgerEntries());
        assertEquals(0, balance());
        assertEquals(ledgerSum(), balance(), "balance must equal the sum of the ledger");
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM admin_audit_logs WHERE action = 'COMPLETE_REFUND' AND target_id = ?",
                Integer.class, approved.id()));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM payment_operator_transaction_ids WHERE source = 'REFUND_PAYOUT' AND payment_id = ?",
                Integer.class, payment.id()));
    }

    @Test
    void simultaneousRefundRequestsForOnePaymentCreateOneRow() throws Exception {
        Callable<Object> request = () -> refundService.requestRefund(providerUser.getId(),
                new RefundRequestDto(payment.id(), "Bought by mistake."));

        List<Object> outcomes = runTogether(List.of(request, request));

        assertEquals(1, successes(outcomes), "exactly one request may be created: " + outcomes);
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM refund_requests WHERE payment_id = ?", Integer.class, payment.id()));
    }

    @Test
    void completionRacingAnApplicationAndAnAdminAdjustmentKeepsBalanceAndLedgerConsistent() throws Exception {
        RefundResponseDto approved = approvedRefund();
        Job job = jobRepository.save(Job.create(customer, "Race job " + unique, "Fix a tap.",
                JobCategory.PLUMBING, "Akwa", null, new BigDecimal("9000")));

        List<Object> outcomes = runTogether(List.of(
                complete(approved.id(), "RACE-PAYOUT-B-" + unique),
                () -> jobApplicationService.applyForJob(job.getId(), providerUser.getId(),
                        new JobApplicationRequestDto("Available.")),
                () -> adminService.adjustProviderCredits(admin.getId(), profile.getId(),
                        new CreditAdjustmentRequestDto(5, true, "Goodwill."), IP)));

        assertInstanceOf(RefundResponseDto.class, outcomes.get(0), "the completion must succeed: " + outcomes);
        assertFalse(outcomes.get(2) instanceof Throwable, "the adjustment must succeed: " + outcomes);

        assertEquals(1, refundLedgerEntries());
        assertEquals(ledgerSum(), balance(),
                "balance must equal the sum of the ledger whatever the order: " + outcomes);
    }

    @Test
    void cancellationRacingCompletionHasExactlyOneWinner() throws Exception {
        RefundResponseDto approved = approvedRefund();

        List<Object> outcomes = runTogether(List.of(
                complete(approved.id(), "RACE-PAYOUT-C-" + unique),
                () -> refundService.cancelRefund(admin.getId(), approved.id(), "Could not be sent.", IP)));

        assertEquals(1, successes(outcomes), "exactly one of cancel / complete may win: " + outcomes);

        String status = jdbc.queryForObject("SELECT refund_status FROM refund_requests WHERE id = ?",
                String.class, approved.id());

        if ("COMPLETED".equals(status)) {
            assertEquals(1, refundLedgerEntries());
            assertEquals(0, balance());
        } else {
            assertEquals("CANCELLED", status);
            assertEquals(0, refundLedgerEntries());
            assertEquals(10, balance());
        }
        assertEquals(ledgerSum(), balance());
    }
}
