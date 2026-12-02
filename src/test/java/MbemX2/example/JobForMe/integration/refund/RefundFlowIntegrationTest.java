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
import MbemX2.example.JobForMe.Entity.AdminAuditLog;
import MbemX2.example.JobForMe.Entity.CreditPackage;
import MbemX2.example.JobForMe.Entity.CreditTransaction;
import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.Notification;
import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.RefundRequest;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.AdminAuditLogRepository;
import MbemX2.example.JobForMe.Repository.CreditPackageRepository;
import MbemX2.example.JobForMe.Repository.CreditTransactionRepository;
import MbemX2.example.JobForMe.Repository.JobRepository;
import MbemX2.example.JobForMe.Repository.NotificationRepository;
import MbemX2.example.JobForMe.Repository.PaymentRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.RefundRequestRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Service.AdminService;
import MbemX2.example.JobForMe.Service.JobApplicationService;
import MbemX2.example.JobForMe.Service.PaymentReviewService;
import MbemX2.example.JobForMe.Service.PaymentService;
import MbemX2.example.JobForMe.Service.RefundService;
import MbemX2.example.JobForMe.enums.JobCategory;
import MbemX2.example.JobForMe.enums.PaymentMethod;
import MbemX2.example.JobForMe.enums.PaymentStatus;
import MbemX2.example.JobForMe.enums.RefundStatus;
import MbemX2.example.JobForMe.enums.RoleName;
import MbemX2.example.JobForMe.enums.TransactionType;
import MbemX2.example.JobForMe.integration.payment.TestPaymentSettings;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Refund lifecycle through the real services and the in-memory test database. Each test is
 * rolled back. Uses the same test-only payment settings as the step 3 tests (one shared context).
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
@TestPropertySource(properties = {
        TestPaymentSettings.MTN_ACCOUNT_NAME,
        TestPaymentSettings.MTN_ACCOUNT_NUMBER,
        TestPaymentSettings.MTN_INSTRUCTIONS_FR,
        TestPaymentSettings.MTN_INSTRUCTIONS_EN,
        TestPaymentSettings.ORANGE_ACCOUNT_NAME,
        TestPaymentSettings.ORANGE_ACCOUNT_NUMBER
})
class RefundFlowIntegrationTest {

    private static final String IP = "127.0.0.1";

    @Autowired private PaymentService paymentService;
    @Autowired private PaymentReviewService paymentReviewService;
    @Autowired private RefundService refundService;
    @Autowired private AdminService adminService;
    @Autowired private JobApplicationService jobApplicationService;
    @Autowired private UserRepository userRepository;
    @Autowired private ProviderProfileRepository providerProfileRepository;
    @Autowired private CreditPackageRepository creditPackageRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private CreditTransactionRepository creditTransactionRepository;
    @Autowired private RefundRequestRepository refundRequestRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private AdminAuditLogRepository adminAuditLogRepository;
    @Autowired private JobRepository jobRepository;

    private User admin;
    private User customer;
    private User providerUser;
    private ProviderProfile profile;
    private CreditPackage tenCredits;
    private int receiptCounter;

    @BeforeEach
    void setUp() {
        admin = User.createCustomer("Refund Admin", "+237690300001", "refund.admin@example.com");
        admin.getRoles().add(RoleName.ADMIN);
        admin = userRepository.save(admin);

        customer = userRepository.save(
                User.createCustomer("Refund Customer", "+237690300002", "refund.customer@example.com"));

        User provider = User.createCustomer("Refund Provider", "+237690300003", "refund.provider@example.com");
        provider.grantServiceProviderRole();
        provider.updateProfilePhoto("https://example.com/photo.jpg");
        providerUser = userRepository.save(provider);

        ProviderProfile newProfile = ProviderProfile.create(providerUser, "Akwa", Set.of("PLUMBING"));
        newProfile.activate();
        profile = providerProfileRepository.save(newProfile);

        tenCredits = creditPackageRepository.save(
                CreditPackage.create("Refund Pack", "Ten credits.", 10, new BigDecimal("5000.00")));
    }

    // ---------------------------------------------------------------- helpers

    /** Buys 10 credits (step 3: create, submit receipt, admin confirms). */
    private PaymentResponseDto buyTenCredits(PaymentMethod method) {
        PaymentResponseDto payment = paymentService.initializePayment(providerUser.getId(),
                new PaymentRequestDto(method, "+237690300003", tenCredits.getId()));
        paymentService.submitOperatorTransactionId(providerUser.getId(), payment.id(),
                new PaymentProofRequestDto("RECEIPT-" + (++receiptCounter)));
        return paymentReviewService.confirm(admin.getId(), payment.id(),
                new ConfirmPaymentRequestDto(null, new BigDecimal("5000"), null), IP);
    }

    private void spendCredits(int count) {
        for (int i = 0; i < count; i++) {
            Job job = jobRepository.save(Job.create(customer, "Refund job " + i + " " + receiptCounter,
                    "Fix the kitchen sink.", JobCategory.PLUMBING, "Akwa", null, new BigDecimal("10000")));
            jobApplicationService.applyForJob(job.getId(), providerUser.getId(), new JobApplicationRequestDto("Available."));
        }
    }

    private void applyOnce() {
        Job job = jobRepository.save(Job.create(customer, "Extra job " + System.nanoTime() % 100000,
                "Paint the wall.", JobCategory.PAINTING, "Akwa", null, new BigDecimal("8000")));
        jobApplicationService.applyForJob(job.getId(), providerUser.getId(), new JobApplicationRequestDto("Available."));
    }

    private int balance() {
        return providerProfileRepository.findById(profile.getId()).orElseThrow().getCreditsBalance();
    }

    private RefundResponseDto requestAndApprove(Long paymentId) {
        RefundResponseDto requested = refundService.requestRefund(providerUser.getId(),
                new RefundRequestDto(paymentId, "Bought by mistake."));
        return refundService.approveRefund(admin.getId(), requested.id(), "Payment verified.", IP);
    }

    private RefundResponseDto complete(Long refundId, String payoutId) {
        return refundService.completeRefund(admin.getId(), refundId,
                new CompleteRefundRequestDto(payoutId, new BigDecimal("5000.00"), "XAF", "Sent by MoMo."), IP);
    }

    private List<CreditTransaction> ledger(TransactionType type) {
        return creditTransactionRepository.findByProviderProfileOrderByCreatedAtDesc(profile).stream()
                .filter(t -> t.getTransactionType() == type).toList();
    }

    private List<String> auditActions() {
        return adminAuditLogRepository.findByAdminOrderByCreatedAtDesc(admin).stream()
                .map(AdminAuditLog::getAction).toList();
    }

    // ---------------------------------------------------------------- tests

    @Test
    void fullRefundAfterSpendingLeavesANegativeBalanceThatBlocksApplicationsUntilRestored() {
        PaymentResponseDto payment = buyTenCredits(PaymentMethod.MTN_MOBILE_MONEY);
        spendCredits(3);
        assertEquals(7, balance());

        RefundResponseDto approved = requestAndApprove(payment.id());
        assertEquals(RefundStatus.APPROVED, approved.status());
        assertEquals(7, balance(), "approval does not change credits");
        assertTrue(ledger(TransactionType.REFUND).isEmpty());

        RefundResponseDto completed = complete(approved.id(), " momo payout 001 ");

        // Refund record
        assertEquals(RefundStatus.COMPLETED, completed.status());
        assertEquals("MOMOPAYOUT001", completed.refundOperatorTransactionId());
        assertEquals("XAF", completed.refundedCurrency());
        assertEquals(10, completed.creditsToReverse());
        assertNotNull(completed.completedAt());
        assertNotNull(completed.reviewedAt());

        // Full reversal into a negative balance, recorded once in the ledger
        assertEquals(-3, balance());
        List<CreditTransaction> refunds = ledger(TransactionType.REFUND);
        assertEquals(1, refunds.size());
        assertEquals(-10, refunds.get(0).getCreditAmount());
        assertEquals(-3, refunds.get(0).getBalanceAfter());
        assertEquals(payment.id(), refunds.get(0).getPayment().getId());

        // Payment history
        PaymentResponseDto refundedPayment = paymentService.getMyPayments(providerUser.getId()).stream()
                .filter(p -> p.id().equals(payment.id())).findFirst().orElseThrow();
        assertEquals(PaymentStatus.REFUNDED, refundedPayment.paymentStatus());
        assertNotNull(refundedPayment.refundedAt());

        // Audit and notifications
        assertTrue(auditActions().containsAll(List.of("CONFIRM_PAYMENT", "APPROVE_REFUND", "COMPLETE_REFUND")));
        List<Notification> notifications = notificationRepository.findByUserOrderByCreatedAtDesc(providerUser);
        assertTrue(notifications.stream().anyMatch(n -> n.getMessage().contains("négatif")));

        // Negative balance blocks new applications with a clear message
        IllegalStateException blocked = assertThrows(IllegalStateException.class, this::applyOnce);
        assertEquals("Your credit balance is -3 after a completed refund. Buy credits to restore it before applying.",
                blocked.getMessage());
        assertEquals(-3, balance());

        // An admin adjustment restores the balance; applying works again
        adminService.adjustProviderCredits(admin.getId(), profile.getId(),
                new CreditAdjustmentRequestDto(5, true, "Restore after refund."), IP);
        assertEquals(2, balance());
        applyOnce();
        assertEquals(1, balance());
    }

    @Test
    void cancellationOfAnApprovedRefundChangesNothingAndBlocksAnyNewRequest() {
        PaymentResponseDto payment = buyTenCredits(PaymentMethod.MTN_MOBILE_MONEY);
        RefundResponseDto approved = requestAndApprove(payment.id());

        RefundResponseDto cancelled = refundService.cancelRefund(admin.getId(), approved.id(),
                "The refund could not be sent.", IP);

        assertEquals(RefundStatus.CANCELLED, cancelled.status());
        assertEquals("The refund could not be sent.", cancelled.cancellationReason());
        assertEquals(10, balance());
        assertEquals(PaymentStatus.SUCCESSFUL, paymentRepository.findById(payment.id()).orElseThrow().getPaymentStatus());
        assertTrue(auditActions().contains("CANCEL_REFUND"));

        assertThrows(IllegalStateException.class, () -> complete(approved.id(), "PAYOUT-CANCELLED"));
        IllegalStateException again = assertThrows(IllegalStateException.class,
                () -> refundService.requestRefund(providerUser.getId(), new RefundRequestDto(payment.id(), "Again.")));
        assertEquals("A refund request already exists for this payment.", again.getMessage());
    }

    @Test
    void aRejectedRefundBlocksAnyNewRequestForTheSamePayment() {
        PaymentResponseDto payment = buyTenCredits(PaymentMethod.MTN_MOBILE_MONEY);
        RefundResponseDto requested = refundService.requestRefund(providerUser.getId(),
                new RefundRequestDto(payment.id(), "Bought by mistake."));
        refundService.rejectRefund(admin.getId(), requested.id(), "Credits already used for the intended purpose.", IP);

        assertThrows(IllegalStateException.class,
                () -> refundService.requestRefund(providerUser.getId(), new RefundRequestDto(payment.id(), "Again.")));
        assertEquals(10, balance());
    }

    @Test
    void aSuspendedProviderCanStillBeRefunded() {
        PaymentResponseDto payment = buyTenCredits(PaymentMethod.MTN_MOBILE_MONEY);
        RefundResponseDto approved = requestAndApprove(payment.id());

        ProviderProfile current = providerProfileRepository.findById(profile.getId()).orElseThrow();
        current.suspend();
        providerProfileRepository.saveAndFlush(current);

        RefundResponseDto completed = complete(approved.id(), "PAYOUT-SUSPENDED");

        assertEquals(RefundStatus.COMPLETED, completed.status());
        assertEquals(0, balance());
    }

    @Test
    void theDatabaseRefusesASecondRefundLedgerEntryForThePayment() {
        PaymentResponseDto payment = buyTenCredits(PaymentMethod.MTN_MOBILE_MONEY);
        RefundResponseDto approved = requestAndApprove(payment.id());
        complete(approved.id(), "PAYOUT-LEDGER");

        Payment entity = paymentRepository.findById(payment.id()).orElseThrow();
        ProviderProfile current = providerProfileRepository.findById(profile.getId()).orElseThrow();

        assertThrows(DataIntegrityViolationException.class, () -> creditTransactionRepository.saveAndFlush(
                CreditTransaction.createForPayment(current, entity, TransactionType.REFUND, -10, -10, "second")));
    }

    @Test
    void theDatabaseRefusesASecondRefundRequestForThePayment() {
        PaymentResponseDto payment = buyTenCredits(PaymentMethod.MTN_MOBILE_MONEY);
        refundService.requestRefund(providerUser.getId(), new RefundRequestDto(payment.id(), "First."));

        Payment entity = paymentRepository.findById(payment.id()).orElseThrow();
        ProviderProfile current = providerProfileRepository.findById(profile.getId()).orElseThrow();

        assertThrows(DataIntegrityViolationException.class,
                () -> refundRequestRepository.saveAndFlush(RefundRequest.create(current, entity, "Direct second row.")));
    }

    @Test
    void aPayoutIdCanNeverBeUsedAsPaymentProofForTheSameMethod() {
        PaymentResponseDto refunded = buyTenCredits(PaymentMethod.MTN_MOBILE_MONEY);
        RefundResponseDto approved = requestAndApprove(refunded.id());
        complete(approved.id(), "PAYOUT-FRAUD-1");

        PaymentResponseDto newMtn = paymentService.initializePayment(providerUser.getId(),
                new PaymentRequestDto(PaymentMethod.MTN_MOBILE_MONEY, "+237690300003", tenCredits.getId()));
        IllegalStateException refused = assertThrows(IllegalStateException.class,
                () -> paymentService.submitOperatorTransactionId(providerUser.getId(), newMtn.id(),
                        new PaymentProofRequestDto("payout-fraud-1")));
        assertEquals("This transaction ID has already been used.", refused.getMessage());

        // Operator-specific uniqueness: the same string under the other operator is independent.
        PaymentResponseDto newOrange = paymentService.initializePayment(providerUser.getId(),
                new PaymentRequestDto(PaymentMethod.ORANGE_MONEY, "+237690300003", tenCredits.getId()));
        assertDoesNotThrow(() -> paymentService.submitOperatorTransactionId(providerUser.getId(), newOrange.id(),
                new PaymentProofRequestDto("PAYOUT-FRAUD-1")));
    }

    @Test
    void thePaymentsOwnReceiptIdIsNotAcceptedAsThePayoutId() {
        PaymentResponseDto payment = buyTenCredits(PaymentMethod.MTN_MOBILE_MONEY);
        RefundResponseDto approved = requestAndApprove(payment.id());

        IllegalStateException refused = assertThrows(IllegalStateException.class,
                () -> complete(approved.id(), payment.operatorTransactionId()));

        assertEquals("This transaction ID has already been used.", refused.getMessage());
        assertEquals(10, balance());
    }

    @Test
    void theAdminReviewRouteUsesTheSameLogicAndRecordsTheAdministrator() {
        PaymentResponseDto payment = buyTenCredits(PaymentMethod.MTN_MOBILE_MONEY);
        RefundResponseDto requested = refundService.requestRefund(providerUser.getId(),
                new RefundRequestDto(payment.id(), "Bought by mistake."));

        adminService.reviewRefundRequest(admin.getId(), requested.id(), RefundStatus.APPROVED, "Verified.", IP);

        RefundRequest stored = refundRequestRepository.findById(requested.id()).orElseThrow();
        assertEquals(RefundStatus.APPROVED, stored.getRefundStatus());
        assertEquals(admin.getId(), stored.getReviewedBy().getId());
        assertEquals(1, auditActions().stream().filter("APPROVE_REFUND"::equals).count());
        assertEquals(10, balance());
    }
}
