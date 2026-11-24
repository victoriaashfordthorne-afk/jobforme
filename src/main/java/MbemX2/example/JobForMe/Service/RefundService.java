
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Refund.RefundRequestDto;
import MbemX2.example.JobForMe.Dto.Refund.RefundResponseDto;
import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.RefundRequest;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Mapper.RefundRequestMapper;
import MbemX2.example.JobForMe.Repository.PaymentRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.RefundRequestRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.PaymentStatus;
import MbemX2.example.JobForMe.enums.RefundStatus;
import MbemX2.example.JobForMe.exception.OperationForbiddenException;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class RefundService {

    private final RefundRequestRepository refundRequestRepository;
    private final PaymentRepository paymentRepository;
    private final ProviderProfileRepository providerProfileRepository;
    private final UserRepository userRepository;

    // Provider submits a refund request
    public RefundResponseDto requestRefund(
            Long userId,
            RefundRequestDto request
    ) {

        ProviderProfile providerProfile = findProviderProfileByUserId(userId);

        Payment payment = paymentRepository.findById(request.paymentId())
                .orElseThrow(() ->
                        new EntityNotFoundException("Payment not found.")
                );

        if (!payment.getProviderProfile().getId().equals(providerProfile.getId())) {
            throw new OperationForbiddenException(
                    "You cannot request a refund for another provider's payment."
            );
        }

        if (payment.getPaymentStatus() != PaymentStatus.SUCCESSFUL) {
            throw new IllegalStateException(
                    "Only successful payments can be refunded."
            );
        }

        if (refundRequestRepository.existsByPayment(payment)) {
            throw new IllegalStateException(
                    "A refund request already exists for this payment."
            );
        }

        RefundRequest refundRequest = RefundRequest.create(
                providerProfile,
                payment,
                request.reason()
        );

        return RefundRequestMapper.toResponseDto(
                refundRequestRepository.save(refundRequest)
        );
    }

    // Provider views their own refund requests
    @Transactional(readOnly = true)
    public List<RefundResponseDto> getMyRefundRequests(Long userId) {

        ProviderProfile providerProfile = findProviderProfileByUserId(userId);

        return refundRequestRepository
                .findByProviderProfileOrderByCreatedAtDesc(providerProfile)
                .stream()
                .map(RefundRequestMapper::toResponseDto)
                .toList();
    }

    // Administrator views refund requests by status
    @Transactional(readOnly = true)
    public List<RefundResponseDto> getRefundRequestsByStatus(
            RefundStatus status
    ) {

        return refundRequestRepository.findByRefundStatus(status)
                .stream()
                .map(RefundRequestMapper::toResponseDto)
                .toList();
    }

    // Administrator retrieves one refund request
    @Transactional(readOnly = true)
    public RefundResponseDto getRefundRequestById(Long refundRequestId) {

        RefundRequest refundRequest = findRefundRequest(refundRequestId);

        return RefundRequestMapper.toResponseDto(refundRequest);
    }

    // Administrator approves a refund request
    public RefundResponseDto approveRefund(
            Long refundRequestId,
            String adminResponse
    ) {

        RefundRequest refundRequest = findRefundRequest(refundRequestId);

        refundRequest.approve(adminResponse);

        return RefundRequestMapper.toResponseDto(
                refundRequestRepository.save(refundRequest)
        );
    }

    // Administrator rejects a refund request
    public RefundResponseDto rejectRefund(
            Long refundRequestId,
            String adminResponse
    ) {

        RefundRequest refundRequest = findRefundRequest(refundRequestId);

        refundRequest.reject(adminResponse);

        return RefundRequestMapper.toResponseDto(
                refundRequestRepository.save(refundRequest)
        );
    }

    // Administrator confirms that the refund has actually been completed
    public RefundResponseDto completeRefund(Long refundRequestId) {

        RefundRequest refundRequest = findRefundRequest(refundRequestId);

        refundRequest.markAsCompleted();

        return RefundRequestMapper.toResponseDto(
                refundRequestRepository.save(refundRequest)
        );
    }

    // Find a provider profile using the authenticated user's ID
    private ProviderProfile findProviderProfileByUserId(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new EntityNotFoundException("User not found.")
                );

        return providerProfileRepository.findByUser(user)
                .orElseThrow(() ->
                        new EntityNotFoundException("Provider profile not found.")
                );
    }

    // Find a refund request
    private RefundRequest findRefundRequest(Long refundRequestId) {

        return refundRequestRepository.findById(refundRequestId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Refund request not found.")
                );
    }
}
