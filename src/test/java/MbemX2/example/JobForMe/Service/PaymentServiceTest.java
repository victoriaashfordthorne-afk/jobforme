
package MbemX2.example.JobForMe.Service;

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
import MbemX2.example.JobForMe.enums.PaymentMethod;
import MbemX2.example.JobForMe.enums.PaymentStatus;

import jakarta.persistence.EntityNotFoundException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private ProviderProfileRepository providerProfileRepository;

    @Mock
    private CreditPackageRepository creditPackageRepository;

    @Mock
    private UserRepository userRepository;

    // Step 3: availability of the payment method and transaction-ID reservations.
    // A Mockito mock's requireAvailable(...) does nothing, i.e. the method is available.
    @Mock
    private PaymentInstructionsService paymentInstructionsService;

    @Mock
    private OperatorTransactionIdService operatorTransactionIdService;

    @InjectMocks
    private PaymentService paymentService;

    private final Long userId = 1L;
    private final Long packageId = 2L;
    private final Long paymentId = 3L;

    // ----------------------------------------------------
    // Helper methods
    // ----------------------------------------------------

    private User createUser() {

        User user = mock(User.class);

        lenient().when(user.getId()).thenReturn(userId);

        return user;
    }

    private ProviderProfile createProviderProfile(User user) {

        ProviderProfile profile = mock(ProviderProfile.class);

        lenient().when(profile.getUser()).thenReturn(user);

        return profile;
    }

    private CreditPackage createCreditPackage(Boolean active) {

        CreditPackage creditPackage = mock(CreditPackage.class);

        // Only the active status is common to all package tests.
        when(creditPackage.getActive()).thenReturn(active);

        return creditPackage;
    }

    private Payment createPayment(
            ProviderProfile profile,
            PaymentMethod method,
            BigDecimal amount,
            Integer credits,
            String reference,
            String phoneNumber
    ) {

        Payment payment = Payment.create(
                profile,
                method,
                amount,
                credits,
                reference,
                phoneNumber
        );

        ReflectionTestUtils.setField(payment, "id", paymentId);

        ReflectionTestUtils.setField(
                payment,
                "createdAt",
                LocalDateTime.now()
        );

        return payment;
    }

    private void mockSuccessfulPaymentSave() {

        when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> {

                    Payment payment = invocation.getArgument(0);

                    ReflectionTestUtils.setField(
                            payment,
                            "id",
                            paymentId
                    );

                    ReflectionTestUtils.setField(
                            payment,
                            "createdAt",
                            LocalDateTime.now()
                    );

                    return payment;
                });
    }

    private void mockInitializationDependencies(
            User user,
            ProviderProfile profile,
            CreditPackage creditPackage
    ) {

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(providerProfileRepository.findByUser(user))
                .thenReturn(Optional.of(profile));

        when(creditPackageRepository.findById(packageId))
                .thenReturn(Optional.of(creditPackage));
    }

    private void mockCreditPackageDetails(CreditPackage creditPackage) {

        when(creditPackage.getPrice())
                .thenReturn(new BigDecimal("5000.00"));

        when(creditPackage.getCreditQuantity())
                .thenReturn(20);
    }

    // ----------------------------------------------------
    // initializePayment() tests
    // ----------------------------------------------------

    @Test
    void initializePayment_shouldCreatePendingPaymentSuccessfully() {

        User user = createUser();
        ProviderProfile profile = createProviderProfile(user);
        CreditPackage creditPackage = createCreditPackage(true);

        mockCreditPackageDetails(creditPackage);

        mockInitializationDependencies(user, profile, creditPackage);
        mockSuccessfulPaymentSave();

        PaymentRequestDto request = new PaymentRequestDto(
                PaymentMethod.MTN_MOBILE_MONEY,
                "+237690123456",
                packageId
        );

        PaymentResponseDto response =
                paymentService.initializePayment(userId, request);

        assertNotNull(response);
        assertEquals(paymentId, response.id());

        assertEquals(
                PaymentMethod.MTN_MOBILE_MONEY,
                response.paymentMethod()
        );

        assertEquals(PaymentStatus.PENDING, response.paymentStatus());
        assertEquals(new BigDecimal("5000.00"), response.amount());
        assertEquals(20, response.creditsToReceive());

        assertNotNull(response.transactionReference());
        assertTrue(response.transactionReference().startsWith("JF-"));

        verify(paymentRepository).save(any(Payment.class));
    }

    @Test
    void initializePayment_shouldSupportOrangeMoney() {

        User user = createUser();
        ProviderProfile profile = createProviderProfile(user);
        CreditPackage creditPackage = createCreditPackage(true);

        mockCreditPackageDetails(creditPackage);

        mockInitializationDependencies(user, profile, creditPackage);
        mockSuccessfulPaymentSave();

        PaymentRequestDto request = new PaymentRequestDto(
                PaymentMethod.ORANGE_MONEY,
                "+237690123456",
                packageId
        );

        PaymentResponseDto response =
                paymentService.initializePayment(userId, request);

        assertNotNull(response);

        assertEquals(
                PaymentMethod.ORANGE_MONEY,
                response.paymentMethod()
        );

        assertEquals(PaymentStatus.PENDING, response.paymentStatus());

        verify(paymentRepository).save(any(Payment.class));
    }

    @Test
    void initializePayment_shouldThrowExceptionWhenUserDoesNotExist() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        PaymentRequestDto request = new PaymentRequestDto(
                PaymentMethod.MTN_MOBILE_MONEY,
                "+237690123456",
                packageId
        );

        assertThrows(
                EntityNotFoundException.class,
                () -> paymentService.initializePayment(userId, request)
        );

        verifyNoInteractions(providerProfileRepository);
        verifyNoInteractions(creditPackageRepository);
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void initializePayment_shouldThrowExceptionWhenProviderProfileDoesNotExist() {

        User user = createUser();

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(providerProfileRepository.findByUser(user))
                .thenReturn(Optional.empty());

        PaymentRequestDto request = new PaymentRequestDto(
                PaymentMethod.MTN_MOBILE_MONEY,
                "+237690123456",
                packageId
        );

        assertThrows(
                EntityNotFoundException.class,
                () -> paymentService.initializePayment(userId, request)
        );

        verifyNoInteractions(creditPackageRepository);
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void initializePayment_shouldThrowExceptionWhenCreditPackageDoesNotExist() {

        User user = createUser();
        ProviderProfile profile = createProviderProfile(user);

        when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));

        when(providerProfileRepository.findByUser(user))
                .thenReturn(Optional.of(profile));

        when(creditPackageRepository.findById(packageId))
                .thenReturn(Optional.empty());

        PaymentRequestDto request = new PaymentRequestDto(
                PaymentMethod.MTN_MOBILE_MONEY,
                "+237690123456",
                packageId
        );

        assertThrows(
                EntityNotFoundException.class,
                () -> paymentService.initializePayment(userId, request)
        );

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void initializePayment_shouldRejectInactiveCreditPackage() {

        User user = createUser();
        ProviderProfile profile = createProviderProfile(user);
        CreditPackage creditPackage = createCreditPackage(false);

        mockInitializationDependencies(user, profile, creditPackage);

        PaymentRequestDto request = new PaymentRequestDto(
                PaymentMethod.MTN_MOBILE_MONEY,
                "+237690123456",
                packageId
        );

        assertThrows(
                IllegalStateException.class,
                () -> paymentService.initializePayment(userId, request)
        );

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void initializePayment_shouldRejectNullActiveStatus() {

        User user = createUser();
        ProviderProfile profile = createProviderProfile(user);
        CreditPackage creditPackage = createCreditPackage(null);

        mockInitializationDependencies(user, profile, creditPackage);

        PaymentRequestDto request = new PaymentRequestDto(
                PaymentMethod.ORANGE_MONEY,
                "+237690123456",
                packageId
        );

        assertThrows(
                IllegalStateException.class,
                () -> paymentService.initializePayment(userId, request)
        );

        verify(paymentRepository, never()).save(any(Payment.class));
    }

    // ----------------------------------------------------
    // getPaymentById() tests
    // ----------------------------------------------------

    @Test
    void getPaymentById_shouldReturnPaymentSuccessfully() {

        User user = createUser();
        ProviderProfile profile = createProviderProfile(user);

        Payment payment = createPayment(
                profile,
                PaymentMethod.MTN_MOBILE_MONEY,
                new BigDecimal("5000.00"),
                20,
                "JF-TEST123",
                "+237690123456"
        );

        when(paymentRepository.findById(paymentId))
                .thenReturn(Optional.of(payment));

        PaymentResponseDto response =
                paymentService.getPaymentById(paymentId, userId);

        assertNotNull(response);
        assertEquals(paymentId, response.id());

        assertEquals(
                PaymentMethod.MTN_MOBILE_MONEY,
                response.paymentMethod()
        );

        assertEquals(PaymentStatus.PENDING, response.paymentStatus());
        assertEquals(new BigDecimal("5000.00"), response.amount());
        assertEquals(20, response.creditsToReceive());
        assertEquals("JF-TEST123", response.transactionReference());
    }

    @Test
    void getPaymentById_shouldRejectUnauthorizedUser() {

        Long anotherUserId = 99L;

        User owner = createUser();
        ProviderProfile profile = createProviderProfile(owner);

        Payment payment = createPayment(
                profile,
                PaymentMethod.MTN_MOBILE_MONEY,
                new BigDecimal("5000.00"),
                20,
                "JF-TEST123",
                "+237690123456"
        );

        when(paymentRepository.findById(paymentId))
                .thenReturn(Optional.of(payment));

        assertThrows(
                IllegalArgumentException.class,
                () -> paymentService.getPaymentById(
                        paymentId,
                        anotherUserId
                )
        );
    }

    @Test
    void getPaymentById_shouldThrowExceptionWhenPaymentDoesNotExist() {

        when(paymentRepository.findById(paymentId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> paymentService.getPaymentById(paymentId, userId)
        );
    }
}
