package MbemX2.example.JobForMe.integration.payment;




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
import MbemX2.example.JobForMe.Service.PaymentService;
import MbemX2.example.JobForMe.enums.PaymentMethod;
import MbemX2.example.JobForMe.enums.PaymentStatus;

import jakarta.persistence.EntityNotFoundException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
// Step 3: creating a payment requires configured payment details (test-only values).
@TestPropertySource(properties = {
        TestPaymentSettings.MTN_ACCOUNT_NAME,
        TestPaymentSettings.MTN_ACCOUNT_NUMBER,
        TestPaymentSettings.MTN_INSTRUCTIONS_FR,
        TestPaymentSettings.MTN_INSTRUCTIONS_EN,
        TestPaymentSettings.ORANGE_ACCOUNT_NAME,
        TestPaymentSettings.ORANGE_ACCOUNT_NUMBER
})
class PaymentServiceIntegrationTest {

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProviderProfileRepository providerProfileRepository;

    @Autowired
    private CreditPackageRepository creditPackageRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    private User providerUser;
    private User anotherUser;
    private ProviderProfile providerProfile;
    private CreditPackage activePackage;

    @BeforeEach
    void setUp() {
        providerUser = userRepository.save(
                User.createCustomer(
                        "John Mbarga",
                        "+237690123456",
                        "john.payment@example.com"
                )
        );

        anotherUser = userRepository.save(
                User.createCustomer(
                        "Peter Tamba",
                        "+237690123457",
                        "peter.payment@example.com"
                )
        );

        providerProfile = providerProfileRepository.save(
                ProviderProfile.create(
                        providerUser,
                        "Bonamoussadi",
                        Set.of("PLUMBING", "ELECTRICITY")
                )
        );

        activePackage = creditPackageRepository.save(
                CreditPackage.create(
                        "Starter Package",
                        "A package containing 5 credits.",
                        5,
                        new BigDecimal("1000.00")
                )
        );
    }

    @Test
    void initializePayment_shouldCreateAndPersistPendingPayment() {
        PaymentRequestDto request = new PaymentRequestDto(
                PaymentMethod.MTN_MOBILE_MONEY,
                "+237690123456",
                activePackage.getId()
        );

        PaymentResponseDto response = paymentService.initializePayment(
                providerUser.getId(),
                request
        );

        assertNotNull(response);
        assertNotNull(response.id());
        assertEquals(PaymentMethod.MTN_MOBILE_MONEY, response.paymentMethod());
        assertEquals(PaymentStatus.PENDING, response.paymentStatus());
        assertEquals(new BigDecimal("1000.00"), response.amount());
        assertEquals(5, response.creditsToReceive());
        assertTrue(response.transactionReference().startsWith("JF-"));
        assertNull(response.paidAt());
        assertNotNull(response.createdAt());

        Payment savedPayment = paymentRepository.findById(response.id())
                .orElseThrow();

        assertEquals(response.transactionReference(),
                savedPayment.getTransactionReference());
        assertEquals(providerProfile.getId(),
                savedPayment.getProviderProfile().getId());
        assertEquals("+237690123456",
                savedPayment.getPaymentPhoneNumber());
    }

    @Test
    void initializePayment_shouldGenerateUniqueTransactionReferences() {
        PaymentRequestDto request = new PaymentRequestDto(
                PaymentMethod.ORANGE_MONEY,
                "+237690123456",
                activePackage.getId()
        );

        PaymentResponseDto firstPayment = paymentService.initializePayment(
                providerUser.getId(),
                request
        );

        PaymentResponseDto secondPayment = paymentService.initializePayment(
                providerUser.getId(),
                request
        );

        assertNotEquals(
                firstPayment.transactionReference(),
                secondPayment.transactionReference()
        );
    }

    @Test
    void initializePayment_shouldThrowExceptionWhenUserDoesNotExist() {
        PaymentRequestDto request = new PaymentRequestDto(
                PaymentMethod.MTN_MOBILE_MONEY,
                "+237690123456",
                activePackage.getId()
        );

        assertThrows(
                EntityNotFoundException.class,
                () -> paymentService.initializePayment(999999L, request)
        );
    }

    @Test
    void initializePayment_shouldThrowExceptionWhenProviderProfileDoesNotExist() {
        PaymentRequestDto request = new PaymentRequestDto(
                PaymentMethod.MTN_MOBILE_MONEY,
                "+237690123457",
                activePackage.getId()
        );

        assertThrows(
                EntityNotFoundException.class,
                () -> paymentService.initializePayment(
                        anotherUser.getId(),
                        request
                )
        );
    }

    @Test
    void initializePayment_shouldThrowExceptionWhenCreditPackageDoesNotExist() {
        PaymentRequestDto request = new PaymentRequestDto(
                PaymentMethod.MTN_MOBILE_MONEY,
                "+237690123456",
                999999L
        );

        assertThrows(
                EntityNotFoundException.class,
                () -> paymentService.initializePayment(
                        providerUser.getId(),
                        request
                )
        );
    }

    @Test
    void initializePayment_shouldRejectInactiveCreditPackage() {
        CreditPackage inactivePackage = CreditPackage.create(
                "Inactive Package",
                "A package that is no longer available.",
                10,
                new BigDecimal("2000.00")
        );

        inactivePackage.deactivate();

        inactivePackage = creditPackageRepository.save(inactivePackage);

        PaymentRequestDto request = new PaymentRequestDto(
                PaymentMethod.ORANGE_MONEY,
                "+237690123456",
                inactivePackage.getId()
        );

        CreditPackage finalInactivePackage = inactivePackage;

        assertThrows(
                IllegalStateException.class,
                () -> paymentService.initializePayment(
                        providerUser.getId(),
                        request
                )
        );

        assertFalse(finalInactivePackage.getActive());
    }

    @Test
    void getPaymentById_shouldReturnPaymentForItsOwner() {
        PaymentRequestDto request = new PaymentRequestDto(
                PaymentMethod.MTN_MOBILE_MONEY,
                "+237690123456",
                activePackage.getId()
        );

        PaymentResponseDto createdPayment = paymentService.initializePayment(
                providerUser.getId(),
                request
        );

        PaymentResponseDto response = paymentService.getPaymentById(
                createdPayment.id(),
                providerUser.getId()
        );

        assertNotNull(response);
        assertEquals(createdPayment.id(), response.id());
        assertEquals(createdPayment.transactionReference(),
                response.transactionReference());
        assertEquals(PaymentStatus.PENDING, response.paymentStatus());
    }

    @Test
    void getPaymentById_shouldThrowExceptionWhenPaymentDoesNotExist() {
        assertThrows(
                EntityNotFoundException.class,
                () -> paymentService.getPaymentById(999999L, providerUser.getId())
        );
    }

    @Test
    void getPaymentById_shouldRejectAccessByAnotherUser() {
        PaymentRequestDto request = new PaymentRequestDto(
                PaymentMethod.MTN_MOBILE_MONEY,
                "+237690123456",
                activePackage.getId()
        );

        PaymentResponseDto createdPayment = paymentService.initializePayment(
                providerUser.getId(),
                request
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> paymentService.getPaymentById(
                        createdPayment.id(),
                        anotherUser.getId()
                )
        );
    }
}
