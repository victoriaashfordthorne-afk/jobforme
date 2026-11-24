package MbemX2.example.JobForMe.integration.payment;

import MbemX2.example.JobForMe.Dto.Payment.ConfirmPaymentRequestDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentProofRequestDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentRequestDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentResponseDto;
import MbemX2.example.JobForMe.Dto.Payment.RejectPaymentRequestDto;
import MbemX2.example.JobForMe.Entity.AdminAuditLog;
import MbemX2.example.JobForMe.Entity.CreditPackage;
import MbemX2.example.JobForMe.Entity.CreditTransaction;
import MbemX2.example.JobForMe.Entity.Notification;
import MbemX2.example.JobForMe.Entity.OperatorTransactionIdReservation;
import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.AdminAuditLogRepository;
import MbemX2.example.JobForMe.Repository.CreditPackageRepository;
import MbemX2.example.JobForMe.Repository.CreditTransactionRepository;
import MbemX2.example.JobForMe.Repository.NotificationRepository;
import MbemX2.example.JobForMe.Repository.OperatorTransactionIdReservationRepository;
import MbemX2.example.JobForMe.Repository.PaymentRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Service.PaymentReviewService;
import MbemX2.example.JobForMe.Service.PaymentService;
import MbemX2.example.JobForMe.enums.NotificationType;
import MbemX2.example.JobForMe.enums.OperatorTransactionIdSource;
import MbemX2.example.JobForMe.enums.PaymentMethod;
import MbemX2.example.JobForMe.enums.PaymentStatus;
import MbemX2.example.JobForMe.enums.RoleName;
import MbemX2.example.JobForMe.enums.TransactionType;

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
 * Manual payment flow against the real services and the test database: create, submit the
 * operator transaction ID, confirm or reject. Each test runs in a transaction that is rolled back.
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
class ManualPaymentFlowIntegrationTest {

    private static final String IP = "127.0.0.1";

    @Autowired private PaymentService paymentService;
    @Autowired private PaymentReviewService paymentReviewService;
    @Autowired private UserRepository userRepository;
    @Autowired private ProviderProfileRepository providerProfileRepository;
    @Autowired private CreditPackageRepository creditPackageRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private CreditTransactionRepository creditTransactionRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private AdminAuditLogRepository adminAuditLogRepository;
    @Autowired private OperatorTransactionIdReservationRepository reservationRepository;

    private User admin;
    private User providerUser;
    private ProviderProfile providerProfile;
    private CreditPackage creditPackage;

    @BeforeEach
    void setUp() {
        admin = User.createCustomer("Flow Admin", "+237690100001", "flow.admin@example.com");
        admin.getRoles().add(RoleName.ADMIN);
        admin = userRepository.save(admin);

        providerUser = userRepository.save(
                User.createCustomer("Flow Provider", "+237690100002", "flow.provider@example.com"));
        providerProfile = providerProfileRepository.save(
                ProviderProfile.create(providerUser, "Akwa", Set.of("PLUMBING")));

        creditPackage = creditPackageRepository.save(
                CreditPackage.create("Flow Pack", "Five credits.", 5, new BigDecimal("2500.00")));
    }

    private PaymentResponseDto newPayment(PaymentMethod method) {
        return paymentService.initializePayment(providerUser.getId(),
                new PaymentRequestDto(method, "+237690100002", creditPackage.getId()));
    }

    private PaymentResponseDto submit(PaymentResponseDto payment, String operatorId) {
        return paymentService.submitOperatorTransactionId(providerUser.getId(), payment.id(),
                new PaymentProofRequestDto(operatorId));
    }

    private PaymentResponseDto confirm(PaymentResponseDto payment, String operatorId) {
        return paymentReviewService.confirm(admin.getId(), payment.id(),
                new ConfirmPaymentRequestDto(operatorId, new BigDecimal("2500"), null), IP);
    }

    private List<CreditTransaction> purchases() {
        return creditTransactionRepository.findByProviderProfileOrderByCreatedAtDesc(providerProfile).stream()
                .filter(t -> t.getTransactionType() == TransactionType.CREDIT_PURCHASE)
                .toList();
    }

    private List<AdminAuditLog> audits(String action) {
        return adminAuditLogRepository.findByAdminOrderByCreatedAtDesc(admin).stream()
                .filter(a -> a.getAction().equals(action))
                .toList();
    }

    @Test
    void confirmationAddsCreditsOnceWithLedgerAuditAndNotification() {
        PaymentResponseDto payment = newPayment(PaymentMethod.MTN_MOBILE_MONEY);
        assertTrue(payment.transactionReference().matches("^JF-[A-Z2-9]{8}$"));

        submit(payment, "mp 2411.0001");

        PaymentResponseDto confirmed = confirm(payment, null);

        assertEquals(PaymentStatus.SUCCESSFUL, confirmed.paymentStatus());
        assertEquals("MP2411.0001", confirmed.operatorTransactionId());
        assertNotNull(confirmed.reviewedAt());
        assertEquals(5, providerProfileRepository.findById(providerProfile.getId()).orElseThrow().getCreditsBalance());

        List<CreditTransaction> purchases = purchases();
        assertEquals(1, purchases.size());
        assertEquals(5, purchases.get(0).getCreditAmount());
        assertEquals(confirmed.id(), purchases.get(0).getPayment().getId());

        List<Notification> notifications = notificationRepository.findByUserOrderByCreatedAtDesc(providerUser);
        assertEquals(1, notifications.size());
        assertEquals(NotificationType.PAYMENT_SUCCESSFUL, notifications.get(0).getNotificationType());
        assertTrue(notifications.get(0).getMessage().contains(payment.transactionReference()));

        assertEquals(1, audits("CONFIRM_PAYMENT").size());
        assertEquals(confirmed.id(), audits("CONFIRM_PAYMENT").get(0).getTargetId());

        // A second confirmation changes nothing.
        PaymentResponseDto again = confirm(payment, null);
        assertEquals(PaymentStatus.SUCCESSFUL, again.paymentStatus());
        assertEquals(5, providerProfileRepository.findById(providerProfile.getId()).orElseThrow().getCreditsBalance());
        assertEquals(1, purchases().size());
        assertEquals(1, notificationRepository.findByUserOrderByCreatedAtDesc(providerUser).size());
        assertEquals(1, audits("CONFIRM_PAYMENT").size());
    }

    @Test
    void theDatabaseRefusesASecondPurchaseEntryForTheSamePayment() {
        PaymentResponseDto payment = newPayment(PaymentMethod.MTN_MOBILE_MONEY);
        submit(payment, "MP-DUPLICATE-1");
        confirm(payment, null);

        Payment entity = paymentRepository.findById(payment.id()).orElseThrow();

        assertThrows(DataIntegrityViolationException.class, () -> creditTransactionRepository.saveAndFlush(
                CreditTransaction.createForPayment(providerProfile, entity, TransactionType.CREDIT_PURCHASE,
                        5, 10, "Second purchase entry for the same payment")));
    }

    @Test
    void providerAndAdministratorCorrectionsKeepEveryIdReservedForever() {
        PaymentResponseDto payment = newPayment(PaymentMethod.MTN_MOBILE_MONEY);
        submit(payment, "OLD-111111");
        submit(payment, "NEW-222222");          // provider correction while pending
        confirm(payment, "ADMIN-333333");       // administrator correction at confirmation

        Payment entity = paymentRepository.findById(payment.id()).orElseThrow();
        List<OperatorTransactionIdReservation> reservations =
                reservationRepository.findByPaymentOrderByCreatedAtAsc(entity);

        assertEquals(List.of("OLD-111111", "NEW-222222", "ADMIN-333333"),
                reservations.stream().map(OperatorTransactionIdReservation::getOperatorTransactionId).toList());
        assertEquals(OperatorTransactionIdSource.ADMIN_CORRECTION, reservations.get(2).getSource());
        assertEquals("ADMIN-333333", entity.getOperatorTransactionId());
        assertTrue(audits("CONFIRM_PAYMENT").get(0).getDescription()
                .contains("corrected from NEW-222222 to ADMIN-333333"));

        // None of the three IDs can be used by another payment with the same method.
        PaymentResponseDto other = newPayment(PaymentMethod.MTN_MOBILE_MONEY);
        for (String used : List.of("OLD-111111", "new-222222", "ADMIN-333333")) {
            IllegalStateException exception = assertThrows(IllegalStateException.class, () -> submit(other, used));
            assertEquals("This transaction ID has already been used.", exception.getMessage());
        }
    }

    @Test
    void theSameIdIsReservedPerPaymentMethod() {
        PaymentResponseDto mtn = newPayment(PaymentMethod.MTN_MOBILE_MONEY);
        PaymentResponseDto orange = newPayment(PaymentMethod.ORANGE_MONEY);

        submit(mtn, "SHARED-12345");

        assertDoesNotThrow(() -> submit(orange, "SHARED-12345"));
    }

    @Test
    void rejectionAddsNoCreditsAndKeepsTheIdReserved() {
        PaymentResponseDto payment = newPayment(PaymentMethod.MTN_MOBILE_MONEY);
        submit(payment, "REJ-123456");

        PaymentResponseDto rejected = paymentReviewService.reject(admin.getId(), payment.id(),
                new RejectPaymentRequestDto("No matching payment on the statement."), IP);

        assertEquals(PaymentStatus.FAILED, rejected.paymentStatus());
        assertEquals("No matching payment on the statement.", rejected.reviewNote());
        assertEquals(0, providerProfileRepository.findById(providerProfile.getId()).orElseThrow().getCreditsBalance());
        assertTrue(purchases().isEmpty());
        assertEquals(1, audits("REJECT_PAYMENT").size());
        assertEquals(NotificationType.GENERAL,
                notificationRepository.findByUserOrderByCreatedAtDesc(providerUser).get(0).getNotificationType());

        // A rejected payment cannot be confirmed, and its ID stays reserved.
        IllegalStateException conflict = assertThrows(IllegalStateException.class, () -> confirm(payment, null));
        assertEquals("A FAILED payment cannot be confirmed.", conflict.getMessage());

        PaymentResponseDto other = newPayment(PaymentMethod.MTN_MOBILE_MONEY);
        assertThrows(IllegalStateException.class, () -> submit(other, "REJ-123456"));
    }

    @Test
    void confirmedAndRefundedPaymentsCannotBeRejectedAndRefundedCannotBeConfirmed() {
        PaymentResponseDto payment = newPayment(PaymentMethod.MTN_MOBILE_MONEY);
        submit(payment, "REF-123456");
        confirm(payment, null);

        RejectPaymentRequestDto reject = new RejectPaymentRequestDto("Too late to reject.");
        assertThrows(IllegalStateException.class,
                () -> paymentReviewService.reject(admin.getId(), payment.id(), reject, IP));

        Payment entity = paymentRepository.findById(payment.id()).orElseThrow();
        entity.markAsRefunded();
        paymentRepository.saveAndFlush(entity);

        IllegalStateException confirmConflict = assertThrows(IllegalStateException.class, () -> confirm(payment, null));
        assertEquals("A REFUNDED payment cannot be confirmed.", confirmConflict.getMessage());
        assertThrows(IllegalStateException.class,
                () -> paymentReviewService.reject(admin.getId(), payment.id(), reject, IP));
    }

    @Test
    void historyListsOnlyTheProvidersOwnPayments() {
        PaymentResponseDto first = newPayment(PaymentMethod.MTN_MOBILE_MONEY);
        PaymentResponseDto second = newPayment(PaymentMethod.ORANGE_MONEY);

        List<Long> ids = paymentService.getMyPayments(providerUser.getId()).stream()
                .map(PaymentResponseDto::id).toList();

        assertEquals(2, ids.size());
        assertTrue(ids.containsAll(List.of(first.id(), second.id())));
    }
}
