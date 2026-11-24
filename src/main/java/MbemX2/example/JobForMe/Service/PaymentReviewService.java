package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Payment.ConfirmPaymentRequestDto;
import MbemX2.example.JobForMe.Dto.Payment.PaymentResponseDto;
import MbemX2.example.JobForMe.Dto.Payment.RejectPaymentRequestDto;

import MbemX2.example.JobForMe.Entity.CreditTransaction;
import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;

import MbemX2.example.JobForMe.Mapper.PaymentMapper;

import MbemX2.example.JobForMe.Repository.CreditTransactionRepository;
import MbemX2.example.JobForMe.Repository.PaymentRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;

import MbemX2.example.JobForMe.enums.NotificationType;
import MbemX2.example.JobForMe.enums.OperatorTransactionIdSource;
import MbemX2.example.JobForMe.enums.PaymentStatus;
import MbemX2.example.JobForMe.enums.RoleName;
import MbemX2.example.JobForMe.enums.TransactionType;

import jakarta.persistence.EntityNotFoundException;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manual review of Mobile Money payments by an administrator.
 *
 * <p>Each decision runs in one transaction with the payment row locked (SELECT ... FOR UPDATE):
 * the payment status, the provider balance, the linked CREDIT_PURCHASE ledger entry, the audit
 * entry and the notification are written together or not at all. A second confirmation of the
 * same payment waits for the lock, then finds it SUCCESSFUL and changes nothing. The unique
 * constraint uk_credit_transactions_payment_type is a second barrier against crediting twice.</p>
 *
 * <p>Lock order is always payment, then provider profile; job applications lock only the
 * provider profile, so no deadlock cycle is possible.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PaymentReviewService {

    static final String TARGET_TYPE = "PAYMENT";
    static final String CONFIRM_ACTION = "CONFIRM_PAYMENT";
    static final String REJECT_ACTION = "REJECT_PAYMENT";

    private final PaymentRepository paymentRepository;
    private final ProviderProfileRepository providerProfileRepository;
    private final CreditTransactionRepository creditTransactionRepository;
    private final UserRepository userRepository;
    private final OperatorTransactionIdService operatorTransactionIdService;
    private final AdminAuditLogService adminAuditLogService;
    private final NotificationService notificationService;

    /**
     * Confirms a pending payment and adds its credits exactly once.
     * Already confirmed: returns the payment unchanged (HTTP 200).
     * FAILED, CANCELLED or REFUNDED: 409.
     */
    public PaymentResponseDto confirm(
            Long adminId,
            Long paymentId,
            ConfirmPaymentRequestDto request,
            String ipAddress) {

        User admin = findAdministrator(adminId);

        Payment payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new EntityNotFoundException("Payment not found."));

        if (payment.getPaymentStatus() == PaymentStatus.SUCCESSFUL) {
            log.info("Payment {} is already confirmed; no change made.", payment.getTransactionReference());
            return PaymentMapper.toResponseDto(payment);
        }

        if (payment.getPaymentStatus() != PaymentStatus.PENDING) {
            throw new IllegalStateException(
                    "A " + payment.getPaymentStatus() + " payment cannot be confirmed."
            );
        }

        if (request.amountReceived() == null
                || request.amountReceived().compareTo(payment.getAmount()) != 0) {
            throw new IllegalStateException(
                    "The amount received does not match the payment amount of "
                            + payment.getAmount().toPlainString() + " XAF."
            );
        }

        // Operator transaction ID: the administrator's verified value, or the provider's.
        String submittedByProvider = payment.getOperatorTransactionId();
        String confirmedId = hasText(request.operatorTransactionId())
                ? OperatorTransactionIdService.normaliseAndValidate(request.operatorTransactionId())
                : submittedByProvider;

        if (confirmedId == null) {
            throw new IllegalStateException(
                    "An operator transaction ID is required to confirm this payment."
            );
        }

        boolean corrected = !confirmedId.equals(submittedByProvider);

        if (corrected) {
            operatorTransactionIdService.reserve(
                    payment,
                    confirmedId,
                    OperatorTransactionIdSource.ADMIN_CORRECTION,
                    admin
            );
            payment.recordOperatorTransactionId(confirmedId);
        }

        // Credits, under the provider row lock shared with job applications.
        ProviderProfile providerProfile = providerProfileRepository
                .findByIdForUpdate(payment.getProviderProfile().getId())
                .orElseThrow(() -> new EntityNotFoundException("Provider profile not found."));

        providerProfile.addCredits(payment.getCreditsToReceive());

        creditTransactionRepository.save(CreditTransaction.createForPayment(
                providerProfile,
                payment,
                TransactionType.CREDIT_PURCHASE,
                payment.getCreditsToReceive(),
                providerProfile.getCreditsBalance(),
                "Credits purchased with payment " + payment.getTransactionReference() + "."
        ));

        providerProfileRepository.save(providerProfile);

        payment.confirm(admin, request.note());
        Payment savedPayment = paymentRepository.save(payment);

        adminAuditLogService.recordAction(
                adminId,
                CONFIRM_ACTION,
                TARGET_TYPE,
                payment.getId(),
                confirmationAuditDescription(payment, submittedByProvider, confirmedId, corrected),
                ipAddress
        );

        notificationService.createNotification(
                providerProfile.getUser().getId(),
                NotificationType.PAYMENT_SUCCESSFUL,
                PaymentNotificationMessages.paymentConfirmed(payment)
        );

        return PaymentMapper.toResponseDto(savedPayment);
    }

    /**
     * Rejects a pending payment. No credits are added and its reservations are kept.
     * Already rejected: returns the payment unchanged (HTTP 200).
     * SUCCESSFUL, REFUNDED or CANCELLED: 409.
     */
    public PaymentResponseDto reject(
            Long adminId,
            Long paymentId,
            RejectPaymentRequestDto request,
            String ipAddress) {

        User admin = findAdministrator(adminId);

        Payment payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new EntityNotFoundException("Payment not found."));

        if (payment.getPaymentStatus() == PaymentStatus.FAILED) {
            log.info("Payment {} is already rejected; no change made.", payment.getTransactionReference());
            return PaymentMapper.toResponseDto(payment);
        }

        if (payment.getPaymentStatus() != PaymentStatus.PENDING) {
            throw new IllegalStateException(
                    "A " + payment.getPaymentStatus() + " payment cannot be rejected."
            );
        }

        String reason = request.reason().trim();

        payment.reject(admin, reason);
        Payment savedPayment = paymentRepository.save(payment);

        adminAuditLogService.recordAction(
                adminId,
                REJECT_ACTION,
                TARGET_TYPE,
                payment.getId(),
                "Rejected payment " + payment.getTransactionReference()
                        + " (" + payment.getPaymentMethod() + ", "
                        + payment.getAmount().toPlainString() + " XAF"
                        + operatorIdText(payment.getOperatorTransactionId())
                        + "). Reason: " + reason,
                ipAddress
        );

        notificationService.createNotification(
                payment.getProviderProfile().getUser().getId(),
                NotificationType.GENERAL,
                PaymentNotificationMessages.paymentRejected(payment, reason)
        );

        return PaymentMapper.toResponseDto(savedPayment);
    }

    private User findAdministrator(Long adminId) {

        User admin = userRepository.findById(adminId)
                .orElseThrow(() -> new EntityNotFoundException("User not found."));

        if (!admin.getRoles().contains(RoleName.ADMIN)) {
            throw new SecurityException("Only administrators can perform this operation.");
        }

        return admin;
    }

    private static String confirmationAuditDescription(
            Payment payment,
            String submittedByProvider,
            String confirmedId,
            boolean corrected) {

        String idText = corrected && submittedByProvider != null
                ? " Operator transaction ID corrected from " + submittedByProvider + " to " + confirmedId + "."
                : " Operator transaction ID " + confirmedId
                + (submittedByProvider == null ? " (entered by the administrator)." : ".");

        return "Confirmed payment " + payment.getTransactionReference()
                + " (" + payment.getPaymentMethod() + ", "
                + payment.getAmount().toPlainString() + " XAF, "
                + payment.getCreditsToReceive() + " credits)."
                + idText
                + (payment.getReviewNote() != null ? " Note: " + payment.getReviewNote() : "");
    }

    private static String operatorIdText(String operatorTransactionId) {
        return operatorTransactionId == null ? "" : ", operator transaction ID " + operatorTransactionId;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
