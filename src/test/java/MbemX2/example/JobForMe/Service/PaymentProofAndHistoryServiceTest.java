package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Payment.PaymentProofRequestDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentRequestDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentResponseDto;
import MbemX2.example.JobForMe.Entity.CreditPackage;
import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.CreditPackageRepository;
import MbemX2.example.JobForMe.Repository.PaymentRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.OperatorTransactionIdSource;
import MbemX2.example.JobForMe.enums.PaymentMethod;
import MbemX2.example.JobForMe.enums.PaymentStatus;
import MbemX2.example.JobForMe.exception.OperationForbiddenException;
import MbemX2.example.JobForMe.exception.ServiceUnavailableException;

import jakarta.persistence.EntityNotFoundException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Step 3 provider-side operations of PaymentService. */
@ExtendWith(MockitoExtension.class)
class PaymentProofAndHistoryServiceTest {

    private static final long USER_ID = 1L;
    private static final long OTHER_USER_ID = 2L;
    private static final long PAYMENT_ID = 10L;

    @Mock private PaymentRepository paymentRepository;
    @Mock private ProviderProfileRepository providerProfileRepository;
    @Mock private CreditPackageRepository creditPackageRepository;
    @Mock private UserRepository userRepository;
    @Mock private PaymentInstructionsService paymentInstructionsService;
    @Mock private OperatorTransactionIdService operatorTransactionIdService;

    @InjectMocks
    private PaymentService paymentService;

    private User user;
    private ProviderProfile profile;
    private Payment payment;

    @BeforeEach
    void setUp() {
        user = mock(User.class);
        lenient().when(user.getId()).thenReturn(USER_ID);
        lenient().when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        profile = mock(ProviderProfile.class);
        lenient().when(profile.getUser()).thenReturn(user);
        lenient().when(providerProfileRepository.findByUser(user)).thenReturn(Optional.of(profile));

        payment = Payment.create(profile, PaymentMethod.ORANGE_MONEY, new BigDecimal("2000.00"), 5,
                "JF-ABCD2345", "+237690000000");
        ReflectionTestUtils.setField(payment, "id", PAYMENT_ID);

        lenient().when(paymentRepository.findByIdForUpdate(PAYMENT_ID)).thenReturn(Optional.of(payment));
        lenient().when(paymentRepository.save(any(Payment.class))).thenAnswer(i -> i.getArgument(0));
    }

    // ================================================================ proof submission

    @Test
    void submitStoresTheNormalisedIdAndReservesIt() {
        PaymentResponseDto response = paymentService.submitOperatorTransactionId(
                USER_ID, PAYMENT_ID, new PaymentProofRequestDto(" pp 2401.abc "));

        assertEquals("PP2401.ABC", response.operatorTransactionId());
        assertNotNull(response.proofSubmittedAt());
        assertEquals(PaymentStatus.PENDING, response.paymentStatus());
        verify(operatorTransactionIdService).reserve(payment, "PP2401.ABC",
                OperatorTransactionIdSource.PROVIDER_SUBMISSION, user);
    }

    @Test
    void theProviderCanCorrectTheIdWhilePendingAndEveryValueIsReserved() {
        paymentService.submitOperatorTransactionId(USER_ID, PAYMENT_ID, new PaymentProofRequestDto("PP-111111"));
        PaymentResponseDto response = paymentService.submitOperatorTransactionId(
                USER_ID, PAYMENT_ID, new PaymentProofRequestDto("PP-222222"));

        assertEquals("PP-222222", response.operatorTransactionId());
        verify(operatorTransactionIdService).reserve(payment, "PP-111111",
                OperatorTransactionIdSource.PROVIDER_SUBMISSION, user);
        verify(operatorTransactionIdService).reserve(payment, "PP-222222",
                OperatorTransactionIdSource.PROVIDER_SUBMISSION, user);
    }

    @Test
    void anotherProviderCannotSubmitForThisPayment() {
        User other = mock(User.class);
        when(other.getId()).thenReturn(OTHER_USER_ID);
        when(userRepository.findById(OTHER_USER_ID)).thenReturn(Optional.of(other));

        assertThrows(OperationForbiddenException.class, () -> paymentService.submitOperatorTransactionId(
                OTHER_USER_ID, PAYMENT_ID, new PaymentProofRequestDto("PP-123456")));

        verify(operatorTransactionIdService, never()).reserve(any(), any(), any(), any());
        assertNull(payment.getOperatorTransactionId());
    }

    @Test
    void submittingForAPaymentThatIsNoLongerPendingIsAConflict() {
        ReflectionTestUtils.setField(payment, "paymentStatus", PaymentStatus.SUCCESSFUL);

        assertThrows(IllegalStateException.class, () -> paymentService.submitOperatorTransactionId(
                USER_ID, PAYMENT_ID, new PaymentProofRequestDto("PP-123456")));

        verify(operatorTransactionIdService, never()).reserve(any(), any(), any(), any());
    }

    @Test
    void anInvalidIdIsRejectedBeforeAnyReservation() {
        assertThrows(IllegalArgumentException.class, () -> paymentService.submitOperatorTransactionId(
                USER_ID, PAYMENT_ID, new PaymentProofRequestDto("AB#")));

        verify(operatorTransactionIdService, never()).reserve(any(), any(), any(), any());
    }

    @Test
    void anIdAlreadyUsedByAnotherPaymentIsAConflictAndNothingIsStored() {
        doThrow(new IllegalStateException("This transaction ID has already been used."))
                .when(operatorTransactionIdService).reserve(any(), any(), any(), any());

        assertThrows(IllegalStateException.class, () -> paymentService.submitOperatorTransactionId(
                USER_ID, PAYMENT_ID, new PaymentProofRequestDto("PP-123456")));

        assertNull(payment.getOperatorTransactionId());
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void submittingForAnUnknownPaymentIsNotFound() {
        when(paymentRepository.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> paymentService.submitOperatorTransactionId(
                USER_ID, 99L, new PaymentProofRequestDto("PP-123456")));
    }

    // ================================================================ history

    @Test
    void myPaymentsAreReturnedNewestFirstFromTheRepository() {
        when(paymentRepository.findByProviderProfileOrderByCreatedAtDesc(profile)).thenReturn(List.of(payment));

        List<PaymentResponseDto> payments = paymentService.getMyPayments(USER_ID);

        assertEquals(1, payments.size());
        assertEquals("JF-ABCD2345", payments.get(0).transactionReference());
        assertEquals("+237690000000", payments.get(0).paymentPhoneNumber());
    }

    // ================================================================ availability (decision 1) and reference

    @Test
    void creatingAPaymentWithAnUnconfiguredMethodIs503AndNothingIsSaved() {
        CreditPackage creditPackage = CreditPackage.create("Pack", "Five credits.", 5, new BigDecimal("2000.00"));
        when(creditPackageRepository.findById(7L)).thenReturn(Optional.of(creditPackage));
        doThrow(new ServiceUnavailableException("Payment by MTN Mobile Money is not available yet."))
                .when(paymentInstructionsService).requireAvailable(PaymentMethod.MTN_MOBILE_MONEY);

        assertThrows(ServiceUnavailableException.class, () -> paymentService.initializePayment(
                USER_ID, new PaymentRequestDto(PaymentMethod.MTN_MOBILE_MONEY, "+237690000000", 7L)));

        verify(paymentRepository, never()).save(any());
    }

    @Test
    void aNewPaymentGetsAShortReference() {
        CreditPackage creditPackage = CreditPackage.create("Pack", "Five credits.", 5, new BigDecimal("2000.00"));
        when(creditPackageRepository.findById(7L)).thenReturn(Optional.of(creditPackage));

        PaymentResponseDto response = paymentService.initializePayment(
                USER_ID, new PaymentRequestDto(PaymentMethod.MTN_MOBILE_MONEY, "+237690000000", 7L));

        assertTrue(response.transactionReference().matches("^JF-[ABCDEFGHJKMNPQRSTUVWXYZ23456789]{8}$"),
                response.transactionReference());
    }

    @Test
    void aReferenceThatAlreadyExistsIsRegenerated() {
        CreditPackage creditPackage = CreditPackage.create("Pack", "Five credits.", 5, new BigDecimal("2000.00"));
        when(creditPackageRepository.findById(7L)).thenReturn(Optional.of(creditPackage));
        when(paymentRepository.existsByTransactionReference(any())).thenReturn(true, true, false);

        paymentService.initializePayment(
                USER_ID, new PaymentRequestDto(PaymentMethod.MTN_MOBILE_MONEY, "+237690000000", 7L));

        verify(paymentRepository, times(3)).existsByTransactionReference(any());
    }
}
