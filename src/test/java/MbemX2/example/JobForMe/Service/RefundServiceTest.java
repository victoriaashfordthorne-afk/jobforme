
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Refund.RefundRequestDto;
import MbemX2.example.JobForMe.Dto.Refund.RefundResponseDto;
import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.RefundRequest;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.PaymentRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.RefundRequestRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.PaymentStatus;
import MbemX2.example.JobForMe.enums.RefundStatus;

import jakarta.persistence.EntityNotFoundException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefundServiceTest {

    @Mock
    private RefundRequestRepository refundRequestRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private ProviderProfileRepository providerProfileRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private RefundService refundService;

    private final Long userId = 1L;
    private final Long profileId = 10L;
    private final Long paymentId = 20L;
    private final Long refundId = 30L;

    // --------------------------------------------------
    // HELPER METHODS
    // --------------------------------------------------

    private User createUser() {

        User user = mock(User.class);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        return user;
    }

    private ProviderProfile createProviderProfile(User user) {

        ProviderProfile profile = mock(ProviderProfile.class);

        lenient().when(profile.getId()).thenReturn(profileId);

        when(providerProfileRepository.findByUser(user))
                .thenReturn(Optional.of(profile));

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

    // --------------------------------------------------
    // REQUEST REFUND
    // --------------------------------------------------

    @Test
    void requestRefundShouldCreatePendingRefund() {

        User user = createUser();
        ProviderProfile profile = createProviderProfile(user);
        Payment payment = createSuccessfulPayment(profile);

        when(paymentRepository.findById(paymentId))
                .thenReturn(Optional.of(payment));

        when(refundRequestRepository.existsByPayment(payment))
                .thenReturn(false);

        when(refundRequestRepository.save(any(RefundRequest.class)))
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
        assertEquals(
                "Payment was made by mistake.",
                result.reason()
        );
        assertEquals(RefundStatus.PENDING, result.status());

        verify(refundRequestRepository).save(any(RefundRequest.class));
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

        verify(paymentRepository, never()).findById(any());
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

        verify(paymentRepository, never()).findById(any());
    }

    @Test
    void requestRefundShouldThrowWhenPaymentDoesNotExist() {

        User user = createUser();
        createProviderProfile(user);

        when(paymentRepository.findById(paymentId))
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

        when(paymentRepository.findById(paymentId))
                .thenReturn(Optional.of(payment));

        RefundRequestDto request =
                new RefundRequestDto(paymentId, "Incorrect payment.");

        // Ownership: returned as HTTP 403.
        assertThrows(
                MbemX2.example.JobForMe.exception.OperationForbiddenException.class,
                () -> refundService.requestRefund(userId, request)
        );

        verify(refundRequestRepository, never()).save(any());
    }

    @Test
    void requestRefundShouldRejectUnsuccessfulPayment() {

        User user = createUser();
        ProviderProfile profile = createProviderProfile(user);

        Payment payment = createSuccessfulPayment(profile);

        when(payment.getPaymentStatus())
                .thenReturn(PaymentStatus.PENDING);

        when(paymentRepository.findById(paymentId))
                .thenReturn(Optional.of(payment));

        RefundRequestDto request =
                new RefundRequestDto(paymentId, "Incorrect payment.");

        assertThrows(
                IllegalStateException.class,
                () -> refundService.requestRefund(userId, request)
        );

        verify(refundRequestRepository, never()).save(any());
    }

    @Test
    void requestRefundShouldRejectDuplicateRequest() {

        User user = createUser();
        ProviderProfile profile = createProviderProfile(user);
        Payment payment = createSuccessfulPayment(profile);

        when(paymentRepository.findById(paymentId))
                .thenReturn(Optional.of(payment));

        when(refundRequestRepository.existsByPayment(payment))
                .thenReturn(true);

        RefundRequestDto request =
                new RefundRequestDto(paymentId, "Incorrect payment.");

        assertThrows(
                IllegalStateException.class,
                () -> refundService.requestRefund(userId, request)
        );

        verify(refundRequestRepository, never()).save(any());
    }

    // --------------------------------------------------
    // GET MY REFUND REQUESTS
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

        verify(refundRequestRepository)
                .findByProviderProfileOrderByCreatedAtDesc(profile);
    }

    @Test
    void getMyRefundRequestsShouldReturnEmptyListWhenNoRequestsExist() {

        User user = createUser();
        ProviderProfile profile = createProviderProfile(user);

        when(refundRequestRepository
                .findByProviderProfileOrderByCreatedAtDesc(profile))
                .thenReturn(List.of());

        List<RefundResponseDto> result =
                refundService.getMyRefundRequests(userId);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    // --------------------------------------------------
    // GET REFUNDS BY STATUS
    // --------------------------------------------------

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
    void getRefundRequestsByStatusShouldReturnEmptyList() {

        when(refundRequestRepository.findByRefundStatus(RefundStatus.REJECTED))
                .thenReturn(List.of());

        List<RefundResponseDto> result =
                refundService.getRefundRequestsByStatus(RefundStatus.REJECTED);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    // --------------------------------------------------
    // GET REFUND BY ID
    // --------------------------------------------------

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
    // APPROVE REFUND
    // --------------------------------------------------

    @Test
    void approveRefundShouldApprovePendingRequest() {

        ProviderProfile profile = mock(ProviderProfile.class);
        Payment payment = createSuccessfulPayment(profile);
        RefundRequest refund = createRefundRequest(profile, payment);

        when(refundRequestRepository.findById(refundId))
                .thenReturn(Optional.of(refund));

        when(refundRequestRepository.save(refund))
                .thenReturn(refund);

        RefundResponseDto result =
                refundService.approveRefund(refundId, "Refund approved.");

        assertEquals(RefundStatus.APPROVED, result.status());
        assertEquals("Refund approved.", result.adminResponse());
        assertNotNull(result.reviewedAt());

        verify(refundRequestRepository).save(refund);
    }

    @Test
    void approveRefundShouldThrowWhenRequestDoesNotExist() {

        when(refundRequestRepository.findById(refundId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> refundService.approveRefund(refundId, "Approved.")
        );

        verify(refundRequestRepository, never()).save(any());
    }

    @Test
    void approveRefundShouldRejectAlreadyReviewedRequest() {

        ProviderProfile profile = mock(ProviderProfile.class);
        Payment payment = createSuccessfulPayment(profile);
        RefundRequest refund = createRefundRequest(profile, payment);

        refund.approve("Already approved.");

        when(refundRequestRepository.findById(refundId))
                .thenReturn(Optional.of(refund));

        assertThrows(
                IllegalStateException.class,
                () -> refundService.approveRefund(refundId, "Approve again.")
        );

        verify(refundRequestRepository, never()).save(any());
    }

    // --------------------------------------------------
    // REJECT REFUND
    // --------------------------------------------------

    @Test
    void rejectRefundShouldRejectPendingRequest() {

        ProviderProfile profile = mock(ProviderProfile.class);
        Payment payment = createSuccessfulPayment(profile);
        RefundRequest refund = createRefundRequest(profile, payment);

        when(refundRequestRepository.findById(refundId))
                .thenReturn(Optional.of(refund));

        when(refundRequestRepository.save(refund))
                .thenReturn(refund);

        RefundResponseDto result =
                refundService.rejectRefund(refundId, "Insufficient evidence.");

        assertEquals(RefundStatus.REJECTED, result.status());
        assertEquals("Insufficient evidence.", result.adminResponse());
        assertNotNull(result.reviewedAt());
    }

    @Test
    void rejectRefundShouldRejectBlankAdminResponse() {

        ProviderProfile profile = mock(ProviderProfile.class);
        Payment payment = createSuccessfulPayment(profile);
        RefundRequest refund = createRefundRequest(profile, payment);

        when(refundRequestRepository.findById(refundId))
                .thenReturn(Optional.of(refund));

        assertThrows(
                IllegalArgumentException.class,
                () -> refundService.rejectRefund(refundId, " ")
        );

        verify(refundRequestRepository, never()).save(any());
    }

    @Test
    void rejectRefundShouldThrowWhenRequestIsNotPending() {

        ProviderProfile profile = mock(ProviderProfile.class);
        Payment payment = createSuccessfulPayment(profile);
        RefundRequest refund = createRefundRequest(profile, payment);

        refund.approve("Approved.");

        when(refundRequestRepository.findById(refundId))
                .thenReturn(Optional.of(refund));

        assertThrows(
                IllegalStateException.class,
                () -> refundService.rejectRefund(refundId, "Reject.")
        );

        verify(refundRequestRepository, never()).save(any());
    }

    // --------------------------------------------------
    // COMPLETE REFUND
    // --------------------------------------------------

    @Test
    void completeRefundShouldMarkApprovedRefundAsCompleted() {

        ProviderProfile profile = mock(ProviderProfile.class);
        Payment payment = mock(Payment.class);

        when(payment.getId()).thenReturn(paymentId);
        when(payment.getAmount()).thenReturn(new BigDecimal("5000.00"));

        RefundRequest refund = createRefundRequest(profile, payment);
        refund.approve("Refund approved.");

        when(refundRequestRepository.findById(refundId))
                .thenReturn(Optional.of(refund));

        when(refundRequestRepository.save(refund))
                .thenReturn(refund);

        RefundResponseDto result =
                refundService.completeRefund(refundId);

        assertEquals(RefundStatus.COMPLETED, result.status());
        assertNotNull(result.reviewedAt());

        verify(payment).markAsRefunded();
        verify(refundRequestRepository).save(refund);
    }

    @Test
    void completeRefundShouldRejectPendingRefund() {

        ProviderProfile profile = mock(ProviderProfile.class);
        Payment payment = createSuccessfulPayment(profile);
        RefundRequest refund = createRefundRequest(profile, payment);

        when(refundRequestRepository.findById(refundId))
                .thenReturn(Optional.of(refund));

        assertThrows(
                IllegalStateException.class,
                () -> refundService.completeRefund(refundId)
        );

        verify(payment, never()).markAsRefunded();
        verify(refundRequestRepository, never()).save(any());
    }

    @Test
    void completeRefundShouldThrowWhenRequestDoesNotExist() {

        when(refundRequestRepository.findById(refundId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> refundService.completeRefund(refundId)
        );
    }
}
