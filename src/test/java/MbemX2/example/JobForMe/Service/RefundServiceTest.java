
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Refund.RefundRequestDto;
import MbemX2.example.JobForMe.Dto.Refund.RefundResponseDto;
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
import MbemX2.example.JobForMe.enums.PaymentStatus;
import MbemX2.example.JobForMe.enums.RefundStatus;
import MbemX2.example.JobForMe.enums.RoleName;
import MbemX2.example.JobForMe.exception.OperationForbiddenException;

import jakarta.persistence.EntityNotFoundException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * RefundService: provider requests, listings, and the approve / reject / cancel decisions.
 * Completion (the credit reversal) is covered in RefundCompletionServiceTest.
 */
@ExtendWith(MockitoExtension.class)
class RefundServiceTest {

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

    private final Long userId = 1L;
    private final Long adminId = 2L;
    private final Long providerUserId = 3L;
    private final Long profileId = 10L;
    private final Long paymentId = 20L;
    private final Long refundId = 30L;
    private static final String IP = "127.0.0.1";

    // --------------------------------------------------
    // HELPER METHODS
    // --------------------------------------------------

    private User createUser() {

        User user = mock(User.class);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        return user;
    }

    private User createAdmin() {

        User admin = mock(User.class);

        lenient().when(admin.getRoles()).thenReturn(new HashSet<>(Set.of(RoleName.ADMIN)));
        lenient().when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));

        return admin;
    }

    private ProviderProfile createProviderProfile(User user) {

        ProviderProfile profile = mock(ProviderProfile.class);

        lenient().when(profile.getId()).thenReturn(profileId);

        when(providerProfileRepository.findByUser(user))
                .thenReturn(Optional.of(profile));

        return profile;
    }

    private ProviderProfile profileWithUser() {

        User providerUser = mock(User.class);
        lenient().when(providerUser.getId()).thenReturn(providerUserId);

        ProviderProfile profile = mock(ProviderProfile.class);
        lenient().when(profile.getId()).thenReturn(profileId);
        lenient().when(profile.getUser()).thenReturn(providerUser);

        return profile;
    }

    private Payment createSuccessfulPayment(ProviderProfile profile) {

        Payment payment = mock(Payment.class);

        lenient().when(payment.getId()).thenReturn(paymentId);

        lenient().when(payment.getProviderProfile())
                .thenReturn(profile);

        lenient().when(payment.getPaymentStatus())
                .thenReturn(PaymentStatus.SUCCESSFUL);

        lenient().when(payment.getAmount())
                .thenReturn(new BigDecimal("5000.00"));

        lenient().when(payment.getTransactionReference())
                .thenReturn("JF-ABCD2345");

        lenient().when(payment.getCreditsToReceive())
                .thenReturn(10);

        return payment;
    }

    private RefundRequest createRefundRequest(
            ProviderProfile profile,
            Payment payment
    ) {

        RefundRequest refund = RefundRequest.create(
                profile,
                payment,
                "Payment was made by mistake."
        );

        ReflectionTestUtils.setField(refund, "id", refundId);
        ReflectionTestUtils.setField(
                refund,
                "createdAt",
                LocalDateTime.now()
        );

        return refund;
    }

    private RefundRequest lockedRefund() {

        ProviderProfile profile = profileWithUser();
        RefundRequest refund = createRefundRequest(profile, createSuccessfulPayment(profile));

        lenient().when(refundRequestRepository.findByIdForUpdate(refundId)).thenReturn(Optional.of(refund));
        lenient().when(refundRequestRepository.save(refund)).thenReturn(refund);

        return refund;
    }

    private void verifyNoDecisionRecorded() {
        verify(refundRequestRepository, never()).save(any());
        verify(adminAuditLogService, never()).recordAction(any(), any(), any(), any(), any(), any());
        verify(notificationService, never()).createNotification(any(), any(NotificationText.class));
    }

    private void verifyNoCreditChange() {
        verify(providerProfileRepository, never()).findByIdForUpdate(any());
        verify(creditTransactionRepository, never()).save(any());
        verify(operatorTransactionIdService, never()).reserveRefundPayout(any(), any(), any());
    }

    // --------------------------------------------------
    // REQUEST REFUND
    // --------------------------------------------------

    @Test
    void requestRefundShouldCreatePendingRefundUnderThePaymentLock() {

        User user = createUser();
        ProviderProfile profile = createProviderProfile(user);
        Payment payment = createSuccessfulPayment(profile);

        when(paymentRepository.findByIdForUpdate(paymentId))
                .thenReturn(Optional.of(payment));

        when(refundRequestRepository.existsByPayment(payment))
                .thenReturn(false);

        when(refundRequestRepository.saveAndFlush(any(RefundRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RefundRequestDto request = new RefundRequestDto(
                paymentId,
                "Payment was made by mistake."
        );

        RefundResponseDto result =
                refundService.requestRefund(userId, request);

        assertNotNull(result);
        assertEquals(paymentId, result.paymentId());
        assertEquals(new BigDecimal("5000.00"), result.amount());
        assertEquals("Payment was made by mistake.", result.reason());
        assertEquals(RefundStatus.PENDING, result.status());
        assertEquals("JF-ABCD2345", result.paymentTransactionReference());
        assertEquals(10, result.creditsToReverse());

        verify(refundRequestRepository).saveAndFlush(any(RefundRequest.class));
        verifyNoCreditChange();
    }

    @Test
    void requestRefundShouldThrowWhenUserDoesNotExist() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        RefundRequestDto request =
                new RefundRequestDto(paymentId, "Incorrect payment.");

        assertThrows(
                EntityNotFoundException.class,
                () -> refundService.requestRefund(userId, request)
        );

        verify(paymentRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void requestRefundShouldThrowWhenProviderProfileDoesNotExist() {

        User user = createUser();

        when(providerProfileRepository.findByUser(user))
                .thenReturn(Optional.empty());

        RefundRequestDto request =
                new RefundRequestDto(paymentId, "Incorrect payment.");

        assertThrows(
                EntityNotFoundException.class,
                () -> refundService.requestRefund(userId, request)
        );

        verify(paymentRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void requestRefundShouldThrowWhenPaymentDoesNotExist() {

        User user = createUser();
        createProviderProfile(user);

        when(paymentRepository.findByIdForUpdate(paymentId))
                .thenReturn(Optional.empty());

        RefundRequestDto request =
                new RefundRequestDto(paymentId, "Incorrect payment.");

        assertThrows(
                EntityNotFoundException.class,
                () -> refundService.requestRefund(userId, request)
        );
    }

    @Test
    void requestRefundShouldRejectAnotherProvidersPayment() {

        User user = createUser();
        createProviderProfile(user);

        ProviderProfile anotherProfile = mock(ProviderProfile.class);

        when(anotherProfile.getId()).thenReturn(99L);

        Payment payment = createSuccessfulPayment(anotherProfile);

        when(paymentRepository.findByIdForUpdate(paymentId))
                .thenReturn(Optional.of(payment));

        RefundRequestDto request =
                new RefundRequestDto(paymentId, "Incorrect payment.");

        // Ownership: returned as HTTP 403.
        assertThrows(
                OperationForbiddenException.class,
                () -> refundService.requestRefund(userId, request)
        );

        verify(refundRequestRepository, never()).saveAndFlush(any());
    }

    @Test
    void requestRefundShouldRejectUnsuccessfulPayment() {

        User user = createUser();
        ProviderProfile profile = createProviderProfile(user);

        Payment payment = createSuccessfulPayment(profile);

        when(payment.getPaymentStatus())
                .thenReturn(PaymentStatus.PENDING);

        when(paymentRepository.findByIdForUpdate(paymentId))
                .thenReturn(Optional.of(payment));

        RefundRequestDto request =
                new RefundRequestDto(paymentId, "Incorrect payment.");

        assertThrows(
                IllegalStateException.class,
                () -> refundService.requestRefund(userId, request)
        );

        verify(refundRequestRepository, never()).saveAndFlush(any());
    }

    @Test
    void requestRefundShouldRejectDuplicateRequest() {

        User user = createUser();
        ProviderProfile profile = createProviderProfile(user);
        Payment payment = createSuccessfulPayment(profile);

        when(paymentRepository.findByIdForUpdate(paymentId))
                .thenReturn(Optional.of(payment));

        when(refundRequestRepository.existsByPayment(payment))
                .thenReturn(true);

        RefundRequestDto request =
                new RefundRequestDto(paymentId, "Incorrect payment.");

        assertThrows(
                IllegalStateException.class,
                () -> refundService.requestRefund(userId, request)
        );

        verify(refundRequestRepository, never()).saveAndFlush(any());
    }

    @Test
    void requestRefundShouldReportARaceLostOnTheUniqueConstraintAsAConflict() {

        User user = createUser();
        ProviderProfile profile = createProviderProfile(user);
        Payment payment = createSuccessfulPayment(profile);

        when(paymentRepository.findByIdForUpdate(paymentId)).thenReturn(Optional.of(payment));
        when(refundRequestRepository.existsByPayment(payment)).thenReturn(false);
        when(refundRequestRepository.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("uk_refund_requests_payment"));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> refundService.requestRefund(userId, new RefundRequestDto(paymentId, "Incorrect payment."))
        );

        assertEquals("A refund request already exists for this payment.", exception.getMessage());
    }

    // --------------------------------------------------
    // LISTINGS
    // --------------------------------------------------

    @Test
    void getMyRefundRequestsShouldReturnProviderRefunds() {

        User user = createUser();
        ProviderProfile profile = createProviderProfile(user);

        Payment payment = createSuccessfulPayment(profile);
        RefundRequest refund = createRefundRequest(profile, payment);

        when(refundRequestRepository
                .findByProviderProfileOrderByCreatedAtDesc(profile))
                .thenReturn(List.of(refund));

        List<RefundResponseDto> result =
                refundService.getMyRefundRequests(userId);

        assertEquals(1, result.size());
        assertEquals(RefundStatus.PENDING, result.get(0).status());
    }

    @Test
    void getMyRefundRequestsShouldReturnEmptyListWhenNoRequestsExist() {

        User user = createUser();
        ProviderProfile profile = createProviderProfile(user);

        when(refundRequestRepository
                .findByProviderProfileOrderByCreatedAtDesc(profile))
                .thenReturn(List.of());

        assertTrue(refundService.getMyRefundRequests(userId).isEmpty());
    }

    @Test
    void getRefundRequestsByStatusShouldReturnMatchingRefunds() {

        ProviderProfile profile = mock(ProviderProfile.class);
        Payment payment = createSuccessfulPayment(profile);
        RefundRequest refund = createRefundRequest(profile, payment);

        when(refundRequestRepository.findByRefundStatus(RefundStatus.PENDING))
                .thenReturn(List.of(refund));

        List<RefundResponseDto> result =
                refundService.getRefundRequestsByStatus(RefundStatus.PENDING);

        assertEquals(1, result.size());
        assertEquals(RefundStatus.PENDING, result.get(0).status());
    }

    @Test
    void getRefundRequestsByStatusShouldAcceptCancelled() {

        when(refundRequestRepository.findByRefundStatus(RefundStatus.CANCELLED))
                .thenReturn(List.of());

        assertTrue(refundService.getRefundRequestsByStatus(RefundStatus.CANCELLED).isEmpty());
    }

    @Test
    void getRefundRequestByIdShouldReturnRefund() {

        ProviderProfile profile = mock(ProviderProfile.class);
        Payment payment = createSuccessfulPayment(profile);
        RefundRequest refund = createRefundRequest(profile, payment);

        when(refundRequestRepository.findById(refundId))
                .thenReturn(Optional.of(refund));

        RefundResponseDto result =
                refundService.getRefundRequestById(refundId);

        assertEquals(refundId, result.id());
        assertEquals(paymentId, result.paymentId());
        assertEquals(RefundStatus.PENDING, result.status());
    }

    @Test
    void getRefundRequestByIdShouldThrowWhenNotFound() {

        when(refundRequestRepository.findById(refundId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> refundService.getRefundRequestById(refundId)
        );
    }

    // --------------------------------------------------
    // APPROVE
    // --------------------------------------------------

    @Test
    void approveRecordsTheAdministratorReasonAuditAndNotificationWithoutTouchingCredits() {

        User admin = createAdmin();
        RefundRequest refund = lockedRefund();

        RefundResponseDto result = refundService.approveRefund(adminId, refundId, "  Payment verified.  ", IP);

        assertEquals(RefundStatus.APPROVED, result.status());
        assertEquals("Payment verified.", result.adminResponse());
        assertNotNull(result.reviewedAt());
        assertSame(admin, refund.getReviewedBy());

        verify(adminAuditLogService).recordAction(eq(adminId), eq("APPROVE_REFUND"), eq("REFUND_REQUEST"),
                eq(refundId), contains("Payment verified."), eq(IP));
        verify(notificationService).createNotification(eq(providerUserId),
                argThat((NotificationText text) -> text.type() == NotificationType.GENERAL && text.message().contains("approuvée")));
        verifyNoCreditChange();
    }

    @Test
    void approveRequiresAReason() {

        createAdmin();
        RefundRequest refund = lockedRefund();

        assertThrows(IllegalArgumentException.class,
                () -> refundService.approveRefund(adminId, refundId, "   ", IP));

        assertEquals(RefundStatus.PENDING, refund.getRefundStatus());
        verifyNoDecisionRecorded();
    }

    @Test
    void approvingTwiceIsAConflict() {

        User admin = createAdmin();
        RefundRequest refund = lockedRefund();
        refund.approve(admin, "First approval.");

        assertThrows(IllegalStateException.class,
                () -> refundService.approveRefund(adminId, refundId, "Second approval.", IP));

        verifyNoDecisionRecorded();
    }

    @Test
    void approveByANonAdministratorIsForbidden() {

        User admin = createAdmin();
        when(admin.getRoles()).thenReturn(new HashSet<>(Set.of(RoleName.SERVICE_PROVIDER)));

        assertThrows(SecurityException.class,
                () -> refundService.approveRefund(adminId, refundId, "Approved.", IP));

        verify(refundRequestRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void approveAnUnknownRefundIsNotFound() {

        createAdmin();
        when(refundRequestRepository.findByIdForUpdate(refundId)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class,
                () -> refundService.approveRefund(adminId, refundId, "Approved.", IP));
    }

    // --------------------------------------------------
    // REJECT
    // --------------------------------------------------

    @Test
    void rejectRecordsTheAdministratorReasonAuditAndNotification() {

        User admin = createAdmin();
        RefundRequest refund = lockedRefund();

        RefundResponseDto result = refundService.rejectRefund(adminId, refundId, "Insufficient evidence.", IP);

        assertEquals(RefundStatus.REJECTED, result.status());
        assertEquals("Insufficient evidence.", result.adminResponse());
        assertSame(admin, refund.getReviewedBy());

        verify(adminAuditLogService).recordAction(eq(adminId), eq("REJECT_REFUND"), eq("REFUND_REQUEST"),
                eq(refundId), contains("Insufficient evidence."), eq(IP));
        verify(notificationService).createNotification(eq(providerUserId),
                argThat((NotificationText text) -> text.type() == NotificationType.GENERAL && text.message().contains("refusée")));
        verifyNoCreditChange();
    }

    @Test
    void rejectRequiresAReason() {

        createAdmin();
        lockedRefund();

        assertThrows(IllegalArgumentException.class,
                () -> refundService.rejectRefund(adminId, refundId, " ", IP));

        verifyNoDecisionRecorded();
    }

    @Test
    void anApprovedRefundCannotBeRejected() {

        User admin = createAdmin();
        RefundRequest refund = lockedRefund();
        refund.approve(admin, "Approved.");

        assertThrows(IllegalStateException.class,
                () -> refundService.rejectRefund(adminId, refundId, "Changed my mind.", IP));

        assertEquals(RefundStatus.APPROVED, refund.getRefundStatus());
        verifyNoDecisionRecorded();
    }

    // --------------------------------------------------
    // CANCEL
    // --------------------------------------------------

    @Test
    void cancelAnApprovedRefundRecordsItAsCancelledNotRejected() {

        User admin = createAdmin();
        RefundRequest refund = lockedRefund();
        refund.approve(admin, "Approved.");

        RefundResponseDto result = refundService.cancelRefund(adminId, refundId,
                "The refund could not be sent.", IP);

        assertEquals(RefundStatus.CANCELLED, result.status());
        assertEquals("The refund could not be sent.", result.cancellationReason());
        assertNotNull(result.cancelledAt());
        assertEquals("Approved.", result.adminResponse(), "the approval reason is kept");
        assertSame(admin, refund.getCancelledBy());

        verify(adminAuditLogService).recordAction(eq(adminId), eq("CANCEL_REFUND"), eq("REFUND_REQUEST"),
                eq(refundId), contains("The refund could not be sent."), eq(IP));
        verify(notificationService).createNotification(eq(providerUserId),
                argThat((NotificationText text) -> text.type() == NotificationType.GENERAL && text.message().contains("annulé")));
        verifyNoCreditChange();
    }

    @Test
    void cancelRequiresAReason() {

        User admin = createAdmin();
        RefundRequest refund = lockedRefund();
        refund.approve(admin, "Approved.");

        assertThrows(IllegalArgumentException.class,
                () -> refundService.cancelRefund(adminId, refundId, "", IP));

        assertEquals(RefundStatus.APPROVED, refund.getRefundStatus());
        verifyNoDecisionRecorded();
    }

    @Test
    void aPendingRefundCannotBeCancelled() {

        createAdmin();
        lockedRefund();

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> refundService.cancelRefund(adminId, refundId, "Cancel.", IP));

        assertTrue(exception.getMessage().contains("reject it instead"));
        verifyNoDecisionRecorded();
    }

    @Test
    void aCompletedRefundCannotBeCancelled() {

        createAdmin();
        RefundRequest refund = lockedRefund();
        ReflectionTestUtils.setField(refund, "refundStatus", RefundStatus.COMPLETED);

        assertThrows(IllegalStateException.class,
                () -> refundService.cancelRefund(adminId, refundId, "Cancel.", IP));

        assertEquals(RefundStatus.COMPLETED, refund.getRefundStatus());
        verifyNoDecisionRecorded();
    }

    @Test
    void decisionsNeverReverseCredits() {

        User admin = createAdmin();
        RefundRequest refund = lockedRefund();

        refundService.approveRefund(adminId, refundId, "Approved.", IP);
        refundService.cancelRefund(adminId, refundId, "Cancelled.", IP);

        verify(providerProfileRepository, never()).findByIdForUpdate(any());
        verify(creditTransactionRepository, never()).save(any());
        verify(paymentRepository, never()).findByIdForUpdate(any());
        verify(refund.getPayment(), never()).markAsRefunded();
        assertSame(admin, refund.getCancelledBy());
        verifyNoMoreInteractions(creditTransactionRepository);
        verify(refund.getProviderProfile(), never()).reverseCreditsForRefund(anyInt());
    }
}
