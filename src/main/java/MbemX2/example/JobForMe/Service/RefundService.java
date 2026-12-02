
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Refund.CompleteRefundRequestDto;
import MbemX2.example.JobForMe.Dto.Refund.RefundRequestDto;
import MbemX2.example.JobForMe.Dto.Refund.RefundResponseDto;
import MbemX2.example.JobForMe.Entity.CreditTransaction;
import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.RefundRequest;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Mapper.RefundRequestMapper;
import MbemX2.example.JobForMe.Repository.CreditTransactionRepository;
import MbemX2.example.JobForMe.Repository.PaymentRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.RefundRequestRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.NotificationType;
import MbemX2.example.JobForMe.enums.PaymentStatus;
import MbemX2.example.JobForMe.enums.RefundStatus;
import MbemX2.example.JobForMe.enums.RoleName;
import MbemX2.example.JobForMe.enums.TransactionType;
import MbemX2.example.JobForMe.exception.OperationForbiddenException;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

/**
 * Refund requests and every administrator decision on them. All admin routes (the
 * /api/refunds actions and /api/admin/refunds/{id}/review) call these methods, so the business
 * rules, the administrator identity and the audit entry are the same whichever route is used.
 *
 * <p>Credits are reversed only by {@link #completeRefund}, when an administrator records that
 * the money was actually sent back. Locks: refund request, then payment, then provider profile
 * (the same provider row lock as job applications, payment confirmation, admin adjustments and
 * the signup bonus).</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class RefundService {

    static final String TARGET_TYPE = "REFUND_REQUEST";

    private final RefundRequestRepository refundRequestRepository;
    private final PaymentRepository paymentRepository;
    private final ProviderProfileRepository providerProfileRepository;
    private final UserRepository userRepository;
    private final CreditTransactionRepository creditTransactionRepository;
    private final OperatorTransactionIdService operatorTransactionIdService;
    private final AdminAuditLogService adminAuditLogService;
    private final NotificationService notificationService;

    // Provider submits a refund request (one per payment, ever)
    public RefundResponseDto requestRefund(
            Long userId,
            RefundRequestDto request
    ) {

        ProviderProfile providerProfile = findProviderProfileByUserId(userId);

        // Lock the payment so two simultaneous requests for it are serialised.
        Payment payment = paymentRepository.findByIdForUpdate(request.paymentId())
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

        try {
            return RefundRequestMapper.toResponseDto(
                    refundRequestRepository.saveAndFlush(refundRequest)
            );
        } catch (DataIntegrityViolationException exception) {
            // uk_refund_requests_payment: another request for this payment won the race.
            throw new IllegalStateException(
                    "A refund request already exists for this payment."
            );
        }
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

        RefundRequest refundRequest = refundRequestRepository.findById(refundRequestId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Refund request not found.")
                );

        return RefundRequestMapper.toResponseDto(refundRequest);
    }

    /** PENDING → APPROVED, with a required reason. No money or credits move. */
    public RefundResponseDto approveRefund(
            Long adminId,
            Long refundRequestId,
            String reason,
            String ipAddress
    ) {

        User admin = findAdministrator(adminId);
        RefundRequest refundRequest = lockRefundRequest(refundRequestId);

        refundRequest.approve(admin, reason);
        RefundRequest saved = refundRequestRepository.save(refundRequest);

        audit(adminId, "APPROVE_REFUND", saved,
                "Approved refund request for payment " + reference(saved)
                        + " (" + saved.getPayment().getAmount().toPlainString() + " XAF). No money sent yet. Reason: "
                        + saved.getAdminResponse(),
                ipAddress);

        notify(saved, RefundNotificationMessages.approved(saved));

        return RefundRequestMapper.toResponseDto(saved);
    }

    /** PENDING → REJECTED, with a required reason. */
    public RefundResponseDto rejectRefund(
            Long adminId,
            Long refundRequestId,
            String reason,
            String ipAddress
    ) {

        User admin = findAdministrator(adminId);
        RefundRequest refundRequest = lockRefundRequest(refundRequestId);

        refundRequest.reject(admin, reason);
        RefundRequest saved = refundRequestRepository.save(refundRequest);

        audit(adminId, "REJECT_REFUND", saved,
                "Rejected refund request for payment " + reference(saved) + ". Reason: " + saved.getAdminResponse(),
                ipAddress);

        notify(saved, RefundNotificationMessages.rejected(saved));

        return RefundRequestMapper.toResponseDto(saved);
    }

    /** APPROVED → CANCELLED, with a required reason, before any money was sent. */
    public RefundResponseDto cancelRefund(
            Long adminId,
            Long refundRequestId,
            String reason,
            String ipAddress
    ) {

        User admin = findAdministrator(adminId);
        RefundRequest refundRequest = lockRefundRequest(refundRequestId);

        refundRequest.cancel(admin, reason);
        RefundRequest saved = refundRequestRepository.save(refundRequest);

        audit(adminId, "CANCEL_REFUND", saved,
                "Cancelled approved refund for payment " + reference(saved)
                        + ". No money was sent and no credits changed. Reason: " + saved.getCancellationReason(),
                ipAddress);

        notify(saved, RefundNotificationMessages.cancelled(saved));

        return RefundRequestMapper.toResponseDto(saved);
    }

    /**
     * APPROVED → COMPLETED: the money was sent back. In one transaction: reserve the payout ID,
     * reverse the full purchased credits (the balance may become negative), record a REFUND
     * ledger entry linked to the payment, mark the payment REFUNDED, audit and notify.
     *
     * <p>Repeated with the same details: returns the refund unchanged (HTTP 200). Repeated with
     * different details: 409.</p>
     */
    public RefundResponseDto completeRefund(
            Long adminId,
            Long refundRequestId,
            CompleteRefundRequestDto request,
            String ipAddress
    ) {

        User admin = findAdministrator(adminId);

        String payoutId = OperatorTransactionIdService.normaliseAndValidate(request.refundOperatorTransactionId());
        String currency = request.currency().trim().toUpperCase(Locale.ROOT);
        BigDecimal amount = request.amountRefunded();

        RefundRequest refundRequest = lockRefundRequest(refundRequestId);

        if (refundRequest.getRefundStatus() == RefundStatus.COMPLETED) {

            if (refundRequest.matchesCompletion(payoutId, amount, currency)) {
                log.info("Refund request {} is already completed with these details; no change made.",
                        refundRequestId);
                return RefundRequestMapper.toResponseDto(refundRequest);
            }

            throw new IllegalStateException(
                    "This refund has already been completed with different details."
            );
        }

        if (refundRequest.getRefundStatus() != RefundStatus.APPROVED) {
            throw new IllegalStateException(
                    "Only approved refunds can be completed."
            );
        }

        if (!Payment.CURRENCY.equals(currency)) {
            throw new IllegalStateException(
                    "Refunds are only made in " + Payment.CURRENCY + "."
            );
        }

        Payment payment = paymentRepository.findByIdForUpdate(refundRequest.getPayment().getId())
                .orElseThrow(() -> new EntityNotFoundException("Payment not found."));

        if (payment.getPaymentStatus() != PaymentStatus.SUCCESSFUL) {
            throw new IllegalStateException(
                    "Only a successful payment can be refunded."
            );
        }

        if (amount.compareTo(payment.getAmount()) != 0) {
            throw new IllegalStateException(
                    "The amount refunded must equal the payment amount of "
                            + payment.getAmount().toPlainString() + " " + Payment.CURRENCY
                            + ". Partial refunds are not supported."
            );
        }

        operatorTransactionIdService.reserveRefundPayout(payment, payoutId, admin);

        // Provider row lock shared with job applications and every other balance change.
        ProviderProfile providerProfile = providerProfileRepository
                .findByIdForUpdate(payment.getProviderProfile().getId())
                .orElseThrow(() -> new EntityNotFoundException("Provider profile not found."));

        int creditsToReverse = payment.getCreditsToReceive();
        int balanceBefore = providerProfile.getCreditsBalance();

        providerProfile.reverseCreditsForRefund(creditsToReverse);

        creditTransactionRepository.save(CreditTransaction.createForPayment(
                providerProfile,
                payment,
                TransactionType.REFUND,
                -creditsToReverse,
                providerProfile.getCreditsBalance(),
                "Credits reversed: payment " + payment.getTransactionReference() + " was refunded."
        ));

        providerProfileRepository.save(providerProfile);

        refundRequest.complete(admin, payoutId, amount, currency, request.note());
        paymentRepository.save(payment);
        RefundRequest saved = refundRequestRepository.save(refundRequest);

        int balanceAfter = providerProfile.getCreditsBalance();

        audit(adminId, "COMPLETE_REFUND", saved,
                "Completed refund for payment " + payment.getTransactionReference()
                        + ": " + amount.toPlainString() + " " + currency
                        + " sent back, operator transaction ID " + payoutId
                        + ". Reversed " + creditsToReverse + " credits; provider balance "
                        + balanceBefore + " -> " + balanceAfter + "."
                        + (saved.getCompletionNote() != null ? " Note: " + saved.getCompletionNote() : ""),
                ipAddress);

        notify(saved, RefundNotificationMessages.completed(saved, creditsToReverse, balanceAfter));

        return RefundRequestMapper.toResponseDto(saved);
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

    private User findAdministrator(Long adminId) {

        User admin = userRepository.findById(adminId)
                .orElseThrow(() -> new EntityNotFoundException("User not found."));

        if (!admin.getRoles().contains(RoleName.ADMIN)) {
            throw new SecurityException("Only administrators can perform this operation.");
        }

        return admin;
    }

    // The first read of the refund request in a decision is the locked one, so its state is current.
    private RefundRequest lockRefundRequest(Long refundRequestId) {

        return refundRequestRepository.findByIdForUpdate(refundRequestId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Refund request not found.")
                );
    }

    private void audit(Long adminId, String action, RefundRequest refundRequest, String description, String ipAddress) {

        adminAuditLogService.recordAction(
                adminId,
                action,
                TARGET_TYPE,
                refundRequest.getId(),
                description,
                ipAddress
        );
    }

    private void notify(RefundRequest refundRequest, String message) {

        notificationService.createNotification(
                refundRequest.getProviderProfile().getUser().getId(),
                NotificationType.GENERAL,
                message
        );
    }

    private static String reference(RefundRequest refundRequest) {
        return refundRequest.getPayment().getTransactionReference();
    }
}
