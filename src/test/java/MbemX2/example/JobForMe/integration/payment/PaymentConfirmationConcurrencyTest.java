package MbemX2.example.JobForMe.integration.payment;

import MbemX2.example.JobForMe.Dto.Payment.ConfirmPaymentRequestDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentProofRequestDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentRequestDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentResponseDto;
import MbemX2.example.JobForMe.Entity.CreditPackage;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.CreditPackageRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Service.PaymentReviewService;
import MbemX2.example.JobForMe.Service.PaymentService;
import MbemX2.example.JobForMe.enums.PaymentMethod;
import MbemX2.example.JobForMe.enums.PaymentStatus;
import MbemX2.example.JobForMe.enums.RoleName;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.PessimisticLockingFailureException;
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
 * Simultaneous requests in real, committed transactions (no test transaction), so the row locks
 * and unique constraints are exercised as in production. The rows created are deleted afterwards.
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
class PaymentConfirmationConcurrencyTest {

    @Autowired private PaymentService paymentService;
    @Autowired private PaymentReviewService paymentReviewService;
    @Autowired private UserRepository userRepository;
    @Autowired private ProviderProfileRepository providerProfileRepository;
    @Autowired private CreditPackageRepository creditPackageRepository;
    @Autowired private JdbcTemplate jdbc;

    private User admin;
    private User providerUser;
    private ProviderProfile profile;
    private CreditPackage creditPackage;

    @BeforeEach
    void setUp() {
        String unique = UUID.randomUUID().toString().substring(0, 8);
        long suffix = Math.abs(unique.hashCode() % 10_000_000L);

        User newAdmin = User.createCustomer("Race Admin", "+2376" + String.format("%07d", suffix) + "1",
                "race.admin." + unique + "@example.com");
        newAdmin.getRoles().add(RoleName.ADMIN);
        admin = userRepository.save(newAdmin);

        providerUser = userRepository.save(User.createCustomer("Race Provider",
                "+2376" + String.format("%07d", suffix) + "2", "race.provider." + unique + "@example.com"));
        profile = providerProfileRepository.save(ProviderProfile.create(providerUser, "Akwa", Set.of("PLUMBING")));
        creditPackage = creditPackageRepository.save(
                CreditPackage.create("Race Pack " + unique, "Seven credits.", 7, new BigDecimal("3500.00")));
    }

    @AfterEach
    void cleanUp() {
        // Test database only: remove everything this test committed, children first.
        Long profileId = profile.getId();
        jdbc.update("DELETE FROM notifications WHERE user_id IN (?, ?)", admin.getId(), providerUser.getId());
        jdbc.update("DELETE FROM admin_audit_logs WHERE admin_id = ?", admin.getId());
        jdbc.update("DELETE FROM credit_transactions WHERE provider_profile_id = ?", profileId);
        jdbc.update("DELETE FROM payment_operator_transaction_ids WHERE payment_id IN "
                + "(SELECT id FROM payments WHERE provider_profile_id = ?)", profileId);
        jdbc.update("DELETE FROM payments WHERE provider_profile_id = ?", profileId);
        jdbc.update("DELETE FROM provider_skills WHERE provider_profile_id = ?", profileId);
        jdbc.update("DELETE FROM provider_profiles WHERE id = ?", profileId);
        jdbc.update("DELETE FROM credit_packages WHERE id = ?", creditPackage.getId());
        jdbc.update("DELETE FROM user_roles WHERE user_id IN (?, ?)", admin.getId(), providerUser.getId());
        jdbc.update("DELETE FROM users WHERE id IN (?, ?)", admin.getId(), providerUser.getId());
    }

    private PaymentResponseDto newPayment() {
        return paymentService.initializePayment(providerUser.getId(),
                new PaymentRequestDto(PaymentMethod.MTN_MOBILE_MONEY, providerUser.getPhoneNumber(), creditPackage.getId()));
    }

    /** Runs the tasks at the same moment and returns their outcomes (result or exception). */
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
        assertTrue(pool.awaitTermination(60, TimeUnit.SECONDS), "requests did not finish");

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

    @Test
    void simultaneousConfirmationsAddTheCreditsExactlyOnce() throws Exception {
        PaymentResponseDto payment = newPayment();
        paymentService.submitOperatorTransactionId(providerUser.getId(), payment.id(),
                new PaymentProofRequestDto("RACE-" + payment.transactionReference()));

        ConfirmPaymentRequestDto request = new ConfirmPaymentRequestDto(null, new BigDecimal("3500.00"), null);
        Callable<Object> confirm = () -> paymentReviewService.confirm(admin.getId(), payment.id(), request, "127.0.0.1");

        List<Object> outcomes = runTogether(List.of(confirm, confirm, confirm));

        // Every request either succeeded (first one confirms, the others see it confirmed) or, if
        // the database gave up waiting for the row lock, failed without changing anything.
        long succeeded = outcomes.stream().filter(PaymentResponseDto.class::isInstance).count();
        assertTrue(succeeded >= 1, "at least one confirmation must succeed: " + outcomes);
        for (Object outcome : outcomes) {
            if (outcome instanceof PaymentResponseDto response) {
                assertEquals(PaymentStatus.SUCCESSFUL, response.paymentStatus());
            } else {
                assertInstanceOf(PessimisticLockingFailureException.class, outcome, String.valueOf(outcome));
            }
        }

        assertEquals(7, jdbc.queryForObject(
                "SELECT credits_balance FROM provider_profiles WHERE id = ?", Integer.class, profile.getId()));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM credit_transactions WHERE payment_id = ? AND transaction_type = 'CREDIT_PURCHASE'",
                Integer.class, payment.id()));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM admin_audit_logs WHERE action = 'CONFIRM_PAYMENT' AND target_id = ?",
                Integer.class, payment.id()));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM notifications WHERE user_id = ? AND notification_type = 'PAYMENT_SUCCESSFUL'",
                Integer.class, providerUser.getId()));
        assertEquals("SUCCESSFUL", jdbc.queryForObject(
                "SELECT payment_status FROM payments WHERE id = ?", String.class, payment.id()));
    }

    @Test
    void twoPaymentsRacingForTheSameOperatorIdReserveItOnlyOnce() throws Exception {
        PaymentResponseDto first = newPayment();
        PaymentResponseDto second = newPayment();
        String operatorId = "SAME-" + first.transactionReference();

        List<Object> outcomes = runTogether(List.of(
                () -> paymentService.submitOperatorTransactionId(providerUser.getId(), first.id(),
                        new PaymentProofRequestDto(operatorId)),
                () -> paymentService.submitOperatorTransactionId(providerUser.getId(), second.id(),
                        new PaymentProofRequestDto(operatorId))));

        long succeeded = outcomes.stream().filter(PaymentResponseDto.class::isInstance).count();
        assertEquals(1, succeeded, "exactly one payment may hold the ID: " + outcomes);

        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM payment_operator_transaction_ids WHERE payment_method = 'MTN_MOBILE_MONEY' "
                        + "AND operator_transaction_id = ?", Integer.class, operatorId));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM payments WHERE id IN (?, ?) AND operator_transaction_id = ?",
                Integer.class, first.id(), second.id(), operatorId));
    }
}
