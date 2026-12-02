package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Refund.CompleteRefundRequestDto;
import MbemX2.example.JobForMe.Dto.Refund.RefundResponseDto;
import MbemX2.example.JobForMe.Entity.CreditTransaction;
import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.RefundRequest;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.CreditTransactionRepository;
import MbemX2.example.JobForMe.Repository.PaymentRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.RefundRequestRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.NotificationType;
import MbemX2.example.JobForMe.enums.PaymentMethod;
import MbemX2.example.JobForMe.enums.PaymentStatus;
import MbemX2.example.JobForMe.enums.RefundStatus;
import MbemX2.example.JobForMe.enums.RoleName;
import MbemX2.example.JobForMe.enums.TransactionType;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * RefundService.completeRefund: the only operation that reverses credits. Uses real Payment,
 * ProviderProfile and RefundRequest objects so the balance and state changes are real.
 */
@ExtendWith(MockitoExtension.class)
class RefundCompletionServiceTest {

    private static final long ADMIN_ID = 1L;
    private static final long PROVIDER_USER_ID = 2L;
    private static final long PROFILE_ID = 10L;
    private static final long PAYMENT_ID = 20L;
    private static final long REFUND_ID = 30L;
    private static final String IP = "127.0.0.1";

    @Mock private RefundRequestRepository refundRequestRepository;
    @Mock private PaymentRepository paymentRepository;
    @Mock private ProviderProfileRepository providerProfileRepository;
    @Mock private UserRepository userRepository;
    @Mock private CreditTransactionRepository creditTransactionRepository;
    @Mock private OperatorTransactionIdService operatorTransactionIdService;
    @Mock private AdminAuditLogService adminAuditLogService;
    @Mock private NotificationService notificationService;

    @InjectMocks
    private RefundService refundService;

    private User admin;
    private ProviderProfile profile;
    private Payment payment;
    private RefundRequest refund;

    @BeforeEach
    void setUp() {
        admin = mock(User.class);
        lenient().when(admin.getRoles()).thenReturn(new HashSet<>(Set.of(RoleName.ADMIN)));
        lenient().when(userRepository.findById(ADMIN_ID)).thenReturn(Optional.of(admin));

        User providerUser = mock(User.class);
        lenient().when(providerUser.getId()).thenReturn(PROVIDER_USER_ID);

        profile = ProviderProfile.create(providerUser, "Akwa", Set.of("PLUMBING"));
        ReflectionTestUtils.setField(profile, "id", PROFILE_ID);
        ReflectionTestUtils.setField(profile, "creditsBalance", 7); // 10 bought, 3 spent

        payment = Payment.create(profile, PaymentMethod.MTN_MOBILE_MONEY,
                new BigDecimal("5000.00"), 10, "JF-ABCD2345", "+237690000000");
        ReflectionTestUtils.setField(payment, "id", PAYMENT_ID);
        payment.confirm(admin, null); // SUCCESSFUL

        refund = RefundRequest.create(profile, payment, "Bought by mistake.");
        ReflectionTestUtils.setField(refund, "id", REFUND_ID);
        refund.approve(admin, "Verified.");

        lenient().when(refundRequestRepository.findByIdForUpdate(REFUND_ID)).thenReturn(Optional.of(refund));
        lenient().when(refundRequestRepository.save(any(RefundRequest.class))).thenAnswer(i -> i.getArgument(0));
        lenient().when(paymentRepository.findByIdForUpdate(PAYMENT_ID)).thenReturn(Optional.of(payment));
        lenient().when(paymentRepository.save(any(Payment.class))).thenAnswer(i -> i.getArgument(0));
        lenient().when(providerProfileRepository.findByIdForUpdate(PROFILE_ID)).thenReturn(Optional.of(profile));
    }

    private static CompleteRefundRequestDto body(String payoutId, String amount, String currency) {
        return new CompleteRefundRequestDto(payoutId, new BigDecimal(amount), currency, "Sent by MoMo.");
    }

    private RefundResponseDto complete(CompleteRefundRequestDto request) {
        return refundService.completeRefund(ADMIN_ID, REFUND_ID, request, IP);
    }

    private void verifyNothingChanged(int expectedBalance) {
        assertEquals(expectedBalance, profile.getCreditsBalance());
        verify(creditTransactionRepository, never()).save(any());
        verify(adminAuditLogService, never()).recordAction(any(), any(), any(), any(), any(), any());
        verify(notificationService, never()).createNotification(any(), any(NotificationText.class));
    }

    @Test
    void completionReversesTheFullCreditsEvenIntoANegativeBalanceAtomically() {
        RefundResponseDto response = complete(body(" op refund 01 ", "5000", "XAF"));

        // Refund record
        assertEquals(RefundStatus.COMPLETED, response.status());
        assertEquals("OPREFUND01", response.refundOperatorTransactionId());
        assertEquals(0, new BigDecimal("5000").compareTo(response.refundedAmount()));
        assertEquals("XAF", response.refundedCurrency());
        assertEquals("Sent by MoMo.", response.completionNote());
        assertNotNull(response.completedAt());
        assertNotNull(response.reviewedAt(), "the approval time is kept");
        assertSame(admin, refund.getCompletedBy());

        // Full reversal: 7 - 10 = -3
        assertEquals(-3, profile.getCreditsBalance());

        ArgumentCaptor<CreditTransaction> ledger = ArgumentCaptor.forClass(CreditTransaction.class);
        verify(creditTransactionRepository, times(1)).save(ledger.capture());
        assertEquals(TransactionType.REFUND, ledger.getValue().getTransactionType());
        assertEquals(-10, ledger.getValue().getCreditAmount());
        assertEquals(-3, ledger.getValue().getBalanceAfter());
        assertSame(payment, ledger.getValue().getPayment());

        // Payment
        assertEquals(PaymentStatus.REFUNDED, payment.getPaymentStatus());
        assertNotNull(payment.getRefundedAt());

        // Payout ID reserved permanently for the payment's method
        verify(operatorTransactionIdService).reserveRefundPayout(payment, "OPREFUND01", admin);

        // Audit and notification
        verify(adminAuditLogService).recordAction(eq(ADMIN_ID), eq("COMPLETE_REFUND"), eq("REFUND_REQUEST"),
                eq(REFUND_ID), contains("7 -> -3"), eq(IP));
        verify(notificationService).createNotification(eq(PROVIDER_USER_ID),
                argThat((NotificationText text) -> text.type() == NotificationType.GENERAL && text.message().contains("négatif")));
    }

    @Test
    void theAmountIsComparedByValueAndTheCurrencyIgnoresCase() {
        assertDoesNotThrow(() -> complete(body("OP-REFUND-02", "5000.0", "xaf")));
        assertEquals("XAF", refund.getRefundedCurrency());
    }

    @Test
    void aDifferentAmountIsRefusedPartialRefundsAreNotSupported() {
        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> complete(body("OP-REFUND-03", "4999.99", "XAF")));

        assertTrue(exception.getMessage().contains("Partial refunds are not supported"));
        assertEquals(RefundStatus.APPROVED, refund.getRefundStatus());
        assertEquals(PaymentStatus.SUCCESSFUL, payment.getPaymentStatus());
        verify(operatorTransactionIdService, never()).reserveRefundPayout(any(), any(), any());
        verifyNothingChanged(7);
    }

    @Test
    void anotherCurrencyIsRefusedBecauseXafIsTheOnlyCurrency() {
        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> complete(body("OP-REFUND-04", "5000", "EUR")));

        assertEquals("Refunds are only made in XAF.", exception.getMessage());
        verify(paymentRepository, never()).findByIdForUpdate(any());
        verifyNothingChanged(7);
    }

    @ParameterizedTest
    @EnumSource(value = RefundStatus.class, names = {"PENDING", "REJECTED", "CANCELLED"})
    void onlyAnApprovedRefundCanBeCompleted(RefundStatus status) {
        ReflectionTestUtils.setField(refund, "refundStatus", status);

        assertThrows(IllegalStateException.class, () -> complete(body("OP-REFUND-05", "5000", "XAF")));

        assertEquals(status, refund.getRefundStatus());
        verifyNothingChanged(7);
    }

    @Test
    void repeatingWithTheSameDetailsChangesNothing() {
        complete(body("OP-REFUND-06", "5000", "XAF"));

        RefundResponseDto again = complete(body(" op-refund-06 ", "5000.00", "XAF"));

        assertEquals(RefundStatus.COMPLETED, again.status());
        assertEquals(-3, profile.getCreditsBalance());
        verify(creditTransactionRepository, times(1)).save(any());
        verify(operatorTransactionIdService, times(1)).reserveRefundPayout(any(), any(), any());
        verify(adminAuditLogService, times(1)).recordAction(any(), any(), any(), any(), any(), any());
        verify(notificationService, times(1)).createNotification(any(), any(NotificationText.class));
    }

    @Test
    void repeatingWithDifferentDetailsIsAConflict() {
        complete(body("OP-REFUND-07", "5000", "XAF"));

        assertThrows(IllegalStateException.class, () -> complete(body("OP-REFUND-OTHER", "5000", "XAF")));

        IllegalStateException amount = assertThrows(IllegalStateException.class,
                () -> complete(body("OP-REFUND-07", "4000", "XAF")));
        assertEquals("This refund has already been completed with different details.", amount.getMessage());

        assertEquals(-3, profile.getCreditsBalance());
        verify(creditTransactionRepository, times(1)).save(any());
    }

    @Test
    void aRefundCompletedBeforeStep4IsNeverCompletedAgain() {
        // Old-style completion: status COMPLETED, no recorded details, no credit reversal.
        ReflectionTestUtils.setField(refund, "refundStatus", RefundStatus.COMPLETED);

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> complete(body("OP-REFUND-08", "5000", "XAF")));

        assertEquals("This refund has already been completed with different details.", exception.getMessage());
        verifyNothingChanged(7);
    }

    @Test
    void aPaymentThatIsNotSuccessfulCannotBeRefunded() {
        ReflectionTestUtils.setField(payment, "paymentStatus", PaymentStatus.REFUNDED);

        assertThrows(IllegalStateException.class, () -> complete(body("OP-REFUND-09", "5000", "XAF")));

        assertEquals(RefundStatus.APPROVED, refund.getRefundStatus());
        verifyNothingChanged(7);
    }

    @Test
    void aPayoutIdAlreadyReservedIsAConflictAndNothingIsReversed() {
        doThrow(new IllegalStateException("This transaction ID has already been used."))
                .when(operatorTransactionIdService).reserveRefundPayout(any(), any(), any());

        assertThrows(IllegalStateException.class, () -> complete(body("OP-REFUND-10", "5000", "XAF")));

        assertEquals(RefundStatus.APPROVED, refund.getRefundStatus());
        assertEquals(PaymentStatus.SUCCESSFUL, payment.getPaymentStatus());
        verify(providerProfileRepository, never()).findByIdForUpdate(any());
        verifyNothingChanged(7);
    }

    @Test
    void aBadlyFormattedPayoutIdIsRejectedBeforeAnything() {
        assertThrows(IllegalArgumentException.class, () -> complete(body("AB#", "5000", "XAF")));

        verify(refundRequestRepository, never()).findByIdForUpdate(any());
        verifyNothingChanged(7);
    }

    @Test
    void onlyAnAdministratorCanComplete() {
        when(admin.getRoles()).thenReturn(new HashSet<>(Set.of(RoleName.SERVICE_PROVIDER)));

        assertThrows(SecurityException.class, () -> complete(body("OP-REFUND-11", "5000", "XAF")));

        verify(refundRequestRepository, never()).findByIdForUpdate(any());
        verifyNothingChanged(7);
    }

    @Test
    void completionWithEnoughCreditsLeavesAPositiveBalanceAndNoNegativeNotice() {
        ReflectionTestUtils.setField(profile, "creditsBalance", 15);

        complete(body("OP-REFUND-12", "5000", "XAF"));

        assertEquals(5, profile.getCreditsBalance());
        verify(notificationService).createNotification(eq(PROVIDER_USER_ID),
                argThat((NotificationText text) -> text.type() == NotificationType.GENERAL && !text.message().contains("négatif")));
    }
}
