
package MbemX2.example.JobForMe.Service;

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

import jakarta.persistence.EntityNotFoundException;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final ProviderProfileRepository providerProfileRepository;
    private final CreditPackageRepository creditPackageRepository;
    private final UserRepository userRepository;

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

        String transactionReference = "JF-"
                + UUID.randomUUID()
                .toString()
                .replace("-", "")
                .toUpperCase();

        Payment payment = Payment.create(
                providerProfile,
                request.paymentMethod(),
                creditPackage.getPrice(),
                creditPackage.getCreditQuantity(),
                transactionReference,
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
}
