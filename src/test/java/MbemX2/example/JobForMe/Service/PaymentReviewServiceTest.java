package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Payment.ConfirmPaymentRequestDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentResponseDto;
import MbemX2.example.JobForMe.Dto.Payment.RejectPaymentRequestDto;
import MbemX2.example.JobForMe.Entity.CreditTransaction;
import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.CreditTransactionRepository;
import MbemX2.example.JobForMe.Repository.PaymentRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.NotificationType;
import MbemX2.example.JobForMe.enums.OperatorTransactionIdSource;
import MbemX2.example.JobForMe.enums.PaymentMethod;
import MbemX2.example.JobForMe.enums.PaymentStatus;
import MbemX2.example.JobForMe.enums.RoleName;
import MbemX2.example.JobForMe.enums.TransactionType;

import jakarta.persistence.EntityNotFoundException;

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
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentReviewServiceTest {

    private static final long ADMIN_ID = 1L;
    private static final long PAYMENT_ID = 10L;
    private static final long PROFILE_ID = 20L;
    private static final long PROVIDER_USER_ID = 30L;
    private static final String IP = "127.0.0.1";
    private static final BigDecimal AMOUNT = new BigDecimal("5000.00");

    @Mock private PaymentRepository paymentRepository;
    @Mock private ProviderProfileRepository providerProfileRepository;
    @Mock private CreditTransactionRepository creditTransactionRepository;
    @Mock private UserRepository userRepository;
    @Mock private OperatorTransactionIdService operatorTransactionIdService;
    @Mock private AdminAuditLogService adminAuditLogService;
    @Mock private NotificationService notificationService;

    @InjectMocks
    private PaymentReviewService service;

    private User admin;
    private ProviderProfile profile;
    private Payment payment;

    @BeforeEach
    void setUp() {
        admin = mock(User.class);
        lenient().when(admin.getRoles()).thenReturn(new HashSet<>(Set.of(RoleName.ADMIN)));
        lenient().when(userRepository.findById(ADMIN_ID)).thenReturn(Optional.of(admin));

        User providerUser = mock(User.class);
        lenient().when(providerUser.getId()).thenReturn(PROVIDER_USER_ID);

        profile = mock(ProviderProfile.class);
        lenient().when(profile.getId()).thenReturn(PROFILE_ID);
        lenient().when(profile.getUser()).thenReturn(providerUser);
        lenient().when(profile.getCreditsBalance()).thenReturn(15);

        payment = Payment.create(profile, PaymentMethod.MTN_MOBILE_MONEY, AMOUNT, 10, "JF-ABCD2345", "+237690000000");
        ReflectionTestUtils.setField(payment, "id", PAYMENT_ID);

        lenient().when(paymentRepository.findByIdForUpdate(PAYMENT_ID)).thenReturn(Optional.of(payment));
        lenient().when(paymentRepository.save(any(Payment.class))).thenAnswer(i -> i.getArgument(0));
        lenient().when(providerProfileRepository.findByIdForUpdate(PROFILE_ID)).thenReturn(Optional.of(profile));
    }

    private static ConfirmPaymentRequestDto confirmRequest(String operatorId, String amount) {
        return new ConfirmPaymentRequestDto(operatorId, new BigDecimal(amount), "Checked.");
    }

    private void verifyNothingCredited() {
        verify(profile, never()).addCredits(anyInt());
        verify(creditTransactionRepository, never()).save(any());
        verify(adminAuditLogService, never()).recordAction(any(), any(), any(), any(), any(), any());
        verify(notificationService, never()).createNotification(any(), any(NotificationText.class));
    }

    // ================================================================ confirm

    @Test
    void confirmAddsCreditsOnceWithALinkedLedgerEntryAuditAndNotification() {
        payment.recordOperatorTransactionId("OP-123456");

        PaymentResponseDto response = service.confirm(ADMIN_ID, PAYMENT_ID, confirmRequest(null, "5000"), IP);

        assertEquals(PaymentStatus.SUCCESSFUL, response.paymentStatus());
        assertEquals("OP-123456", response.operatorTransactionId());
        assertNotNull(response.paidAt());
        assertEquals("Checked.", response.reviewNote());

        verify(profile, times(1)).addCredits(10);

        ArgumentCaptor<CreditTransaction> ledger = ArgumentCaptor.forClass(CreditTransaction.class);
        verify(creditTransactionRepository, times(1)).save(ledger.capture());
        assertEquals(TransactionType.CREDIT_PURCHASE, ledger.getValue().getTransactionType());
        assertEquals(10, ledger.getValue().getCreditAmount());
        assertEquals(15, ledger.getValue().getBalanceAfter());
        assertSame(payment, ledger.getValue().getPayment());

        // The provider's own ID needs no new reservation.
        verify(operatorTransactionIdService, never()).reserve(any(), any(), any(), any());

        ArgumentCaptor<String> description = ArgumentCaptor.forClass(String.class);
        verify(adminAuditLogService).recordAction(eq(ADMIN_ID), eq("CONFIRM_PAYMENT"), eq("PAYMENT"),
                eq(PAYMENT_ID), description.capture(), eq(IP));
        assertTrue(description.getValue().contains("JF-ABCD2345"));
        assertTrue(description.getValue().contains("OP-123456"));

        verify(notificationService).createNotification(eq(PROVIDER_USER_ID),
                argThat((NotificationText text) -> text.type() == NotificationType.PAYMENT_SUCCESSFUL && text.message().contains("JF-ABCD2345")));
    }

    @Test
    void confirmAcceptsTheAmountWhateverItsScale() {
        payment.recordOperatorTransactionId("OP-123456");

        assertDoesNotThrow(() -> service.confirm(ADMIN_ID, PAYMENT_ID, confirmRequest(null, "5000.0"), IP));
    }

    @Test
    void confirmWithACorrectedIdReservesItAndAuditsBothValues() {
        payment.recordOperatorTransactionId("OP-111111");

        PaymentResponseDto response =
                service.confirm(ADMIN_ID, PAYMENT_ID, confirmRequest(" op-222222 ", "5000.00"), IP);

        assertEquals("OP-222222", response.operatorTransactionId());
        verify(operatorTransactionIdService).reserve(payment, "OP-222222",
                OperatorTransactionIdSource.ADMIN_CORRECTION, admin);

        ArgumentCaptor<String> description = ArgumentCaptor.forClass(String.class);
        verify(adminAuditLogService).recordAction(any(), any(), any(), any(), description.capture(), any());
        assertTrue(description.getValue().contains("corrected from OP-111111 to OP-222222"),
                description.getValue());
    }

    @Test
    void confirmWithAnIdEnteredByTheAdministratorWhenTheProviderGaveNone() {
        PaymentResponseDto response =
                service.confirm(ADMIN_ID, PAYMENT_ID, confirmRequest("OP-333333", "5000.00"), IP);

        assertEquals("OP-333333", response.operatorTransactionId());
        verify(operatorTransactionIdService).reserve(payment, "OP-333333",
                OperatorTransactionIdSource.ADMIN_CORRECTION, admin);
        verify(profile).addCredits(10);
    }

    @Test
    void confirmWithoutAnyOperatorIdIsRefused() {
        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> service.confirm(ADMIN_ID, PAYMENT_ID, confirmRequest(null, "5000.00"), IP));

        assertEquals("An operator transaction ID is required to confirm this payment.", exception.getMessage());
        assertEquals(PaymentStatus.PENDING, payment.getPaymentStatus());
        verifyNothingCredited();
    }

    @Test
    void confirmWithAWrongAmountIsRefused() {
        payment.recordOperatorTransactionId("OP-123456");

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> service.confirm(ADMIN_ID, PAYMENT_ID, confirmRequest(null, "4999.99"), IP));

        assertTrue(exception.getMessage().contains("does not match"));
        assertEquals(PaymentStatus.PENDING, payment.getPaymentStatus());
        verifyNothingCredited();
    }

    @Test
    void confirmingAnAlreadyConfirmedPaymentChangesNothing() {
        payment.recordOperatorTransactionId("OP-123456");
        payment.confirm(admin, null);

        PaymentResponseDto response = service.confirm(ADMIN_ID, PAYMENT_ID, confirmRequest(null, "5000.00"), IP);

        assertEquals(PaymentStatus.SUCCESSFUL, response.paymentStatus());
        verifyNothingCredited();
        verify(paymentRepository, never()).save(any());
        verify(providerProfileRepository, never()).findByIdForUpdate(any());
    }

    @ParameterizedTest
    @EnumSource(value = PaymentStatus.class, names = {"FAILED", "CANCELLED", "REFUNDED"})
    void confirmingAFailedCancelledOrRefundedPaymentIsAConflict(PaymentStatus status) {
        ReflectionTestUtils.setField(payment, "paymentStatus", status);

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> service.confirm(ADMIN_ID, PAYMENT_ID, confirmRequest("OP-123456", "5000.00"), IP));

        assertEquals("A " + status + " payment cannot be confirmed.", exception.getMessage());
        verifyNothingCredited();
    }

    @Test
    void confirmWithAnIdReservedByAnotherPaymentAddsNoCredits() {
        doThrow(new IllegalStateException("This transaction ID has already been used."))
                .when(operatorTransactionIdService).reserve(any(), any(), any(), any());

        assertThrows(IllegalStateException.class,
                () -> service.confirm(ADMIN_ID, PAYMENT_ID, confirmRequest("OP-999999", "5000.00"), IP));

        assertEquals(PaymentStatus.PENDING, payment.getPaymentStatus());
        verifyNothingCredited();
    }

    @Test
    void confirmByANonAdministratorIsForbidden() {
        when(admin.getRoles()).thenReturn(new HashSet<>(Set.of(RoleName.CUSTOMER)));

        assertThrows(SecurityException.class,
                () -> service.confirm(ADMIN_ID, PAYMENT_ID, confirmRequest("OP-123456", "5000.00"), IP));

        verify(paymentRepository, never()).findByIdForUpdate(any());
        verifyNothingCredited();
    }

    @Test
    void confirmAnUnknownPaymentIsNotFound() {
        when(paymentRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> service.confirm(ADMIN_ID, 99L, confirmRequest("OP-123456", "5000.00"), IP));
    }

    // ================================================================ reject

    @Test
    void rejectMarksThePaymentFailedWithoutCreditsAndRecordsAuditAndNotification() {
        payment.recordOperatorTransactionId("OP-123456");

        PaymentResponseDto response = service.reject(ADMIN_ID, PAYMENT_ID,
                new RejectPaymentRequestDto("  No payment found on the statement.  "), IP);

        assertEquals(PaymentStatus.FAILED, response.paymentStatus());
        assertEquals("No payment found on the statement.", response.reviewNote());
        assertNull(response.paidAt());

        verify(profile, never()).addCredits(anyInt());
        verify(creditTransactionRepository, never()).save(any());
        verify(adminAuditLogService).recordAction(eq(ADMIN_ID), eq("REJECT_PAYMENT"), eq("PAYMENT"),
                eq(PAYMENT_ID), contains("No payment found on the statement."), eq(IP));
        verify(notificationService).createNotification(eq(PROVIDER_USER_ID),
                argThat((NotificationText text) -> text.type() == NotificationType.GENERAL && text.message().contains("No payment found on the statement.")));
    }

    @Test
    void rejectingAnAlreadyRejectedPaymentChangesNothing() {
        ReflectionTestUtils.setField(payment, "paymentStatus", PaymentStatus.FAILED);

        PaymentResponseDto response = service.reject(ADMIN_ID, PAYMENT_ID,
                new RejectPaymentRequestDto("Second rejection."), IP);

        assertEquals(PaymentStatus.FAILED, response.paymentStatus());
        verify(paymentRepository, never()).save(any());
        verify(adminAuditLogService, never()).recordAction(any(), any(), any(), any(), any(), any());
        verify(notificationService, never()).createNotification(any(), any(NotificationText.class));
    }

    @ParameterizedTest
    @EnumSource(value = PaymentStatus.class, names = {"SUCCESSFUL", "CANCELLED", "REFUNDED"})
    void rejectingAConfirmedCancelledOrRefundedPaymentIsAConflict(PaymentStatus status) {
        ReflectionTestUtils.setField(payment, "paymentStatus", status);

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> service.reject(ADMIN_ID, PAYMENT_ID, new RejectPaymentRequestDto("Not valid."), IP));

        assertEquals("A " + status + " payment cannot be rejected.", exception.getMessage());
        assertEquals(status, payment.getPaymentStatus());
        verify(adminAuditLogService, never()).recordAction(any(), any(), any(), any(), any(), any());
    }

    @Test
    void rejectByANonAdministratorIsForbidden() {
        when(admin.getRoles()).thenReturn(new HashSet<>(Set.of(RoleName.SERVICE_PROVIDER)));

        assertThrows(SecurityException.class,
                () -> service.reject(ADMIN_ID, PAYMENT_ID, new RejectPaymentRequestDto("Not valid."), IP));

        assertEquals(PaymentStatus.PENDING, payment.getPaymentStatus());
    }
}
