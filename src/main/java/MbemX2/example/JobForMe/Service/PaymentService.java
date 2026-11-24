
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Payment.PaymentProofRequestDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentRequestDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentResponseDto;

import MbemX2.example.JobForMe.Entity.CreditPackage;
import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;

import MbemX2.example.JobForMe.Mapper.PaymentMapper;

import MbemX2.example.JobForMe.Repository.CreditPackageRepository;
import MbemX2.example.JobForMe.Repository.PaymentRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;

import MbemX2.example.JobForMe.enums.OperatorTransactionIdSource;
import MbemX2.example.JobForMe.enums.PaymentStatus;
import MbemX2.example.JobForMe.exception.OperationForbiddenException;

import jakarta.persistence.EntityNotFoundException;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class PaymentService {

    private static final int REFERENCE_ATTEMPTS = 5;

    private final PaymentRepository paymentRepository;
    private final ProviderProfileRepository providerProfileRepository;
    private final CreditPackageRepository creditPackageRepository;
    private final UserRepository userRepository;
    private final PaymentInstructionsService paymentInstructionsService;
    private final OperatorTransactionIdService operatorTransactionIdService;

    // Initialize a pending payment
    public PaymentResponseDto initializePayment(
            Long userId,
            PaymentRequestDto request) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "User not found."
                ));

        ProviderProfile providerProfile =
                providerProfileRepository.findByUser(user)
                        .orElseThrow(() -> new EntityNotFoundException(
                                "You must create a provider profile before purchasing credits."
                        ));

        CreditPackage creditPackage =
                creditPackageRepository.findById(request.creditPackageId())
                        .orElseThrow(() -> new EntityNotFoundException(
                                "Credit package not found."
                        ));

        if (!Boolean.TRUE.equals(creditPackage.getActive())) {
            throw new IllegalStateException(
                    "This credit package is currently unavailable."
            );
        }

        // 503 until the platform has configured this method's official payment details.
        paymentInstructionsService.requireAvailable(request.paymentMethod());

        Payment payment = Payment.create(
                providerProfile,
                request.paymentMethod(),
                creditPackage.getPrice(),
                creditPackage.getCreditQuantity(),
                newTransactionReference(),
                request.paymentPhoneNumber()
        );

        Payment savedPayment = paymentRepository.save(payment);

        return PaymentMapper.toResponseDto(savedPayment);
    }

    // Retrieve a payment belonging to the authenticated user
    @Transactional(readOnly = true)
    public PaymentResponseDto getPaymentById(
            Long paymentId,
            Long userId) {

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Payment not found with ID: " + paymentId
                ));

        if (!payment.getProviderProfile()
                .getUser()
                .getId()
                .equals(userId)) {

            throw new IllegalArgumentException(
                    "You are not authorized to access this payment."
            );
        }

        return PaymentMapper.toResponseDto(payment);
    }

    // The authenticated provider's payments, newest first
    @Transactional(readOnly = true)
    public List<PaymentResponseDto> getMyPayments(Long userId) {

        ProviderProfile providerProfile = findProviderProfile(userId);

        return paymentRepository
                .findByProviderProfileOrderByCreatedAtDesc(providerProfile)
                .stream()
                .map(PaymentMapper::toResponseDto)
                .toList();
    }

    /**
     * The provider records (or corrects, while pending) the operator transaction ID of their
     * payment. Every submitted ID stays reserved permanently for this payment.
     */
    public PaymentResponseDto submitOperatorTransactionId(
            Long userId,
            Long paymentId,
            PaymentProofRequestDto request) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found."));

        Payment payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new EntityNotFoundException("Payment not found."));

        if (!payment.getProviderProfile().getUser().getId().equals(user.getId())) {
            throw new OperationForbiddenException(
                    "You cannot submit a transaction ID for another provider's payment."
            );
        }

        if (payment.getPaymentStatus() != PaymentStatus.PENDING) {
            throw new IllegalStateException(
                    "The transaction ID can only be changed while the payment is pending."
            );
        }

        String operatorTransactionId =
                OperatorTransactionIdService.normaliseAndValidate(request.operatorTransactionId());

        operatorTransactionIdService.reserve(
                payment,
                operatorTransactionId,
                OperatorTransactionIdSource.PROVIDER_SUBMISSION,
                user
        );

        payment.recordOperatorTransactionId(operatorTransactionId);

        return PaymentMapper.toResponseDto(paymentRepository.save(payment));
    }

    private ProviderProfile findProviderProfile(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found."));

        return providerProfileRepository.findByUser(user)
                .orElseThrow(() -> new EntityNotFoundException("Provider profile not found."));
    }

    // Short reference that is easy to type in a Mobile Money payment note; checked for
    // uniqueness here and guaranteed by the uk_payment_reference constraint.
    private String newTransactionReference() {

        for (int attempt = 0; attempt < REFERENCE_ATTEMPTS; attempt++) {

            String reference = PaymentReferences.generate();

            if (!paymentRepository.existsByTransactionReference(reference)) {
                return reference;
            }
        }

        throw new IllegalStateException(
                "Could not generate a unique payment reference. Please try again."
        );
    }
}
