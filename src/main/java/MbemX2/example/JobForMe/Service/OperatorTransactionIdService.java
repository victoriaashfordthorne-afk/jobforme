package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Entity.OperatorTransactionIdReservation;
import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.OperatorTransactionIdReservationRepository;
import MbemX2.example.JobForMe.enums.OperatorTransactionIdSource;

import lombok.RequiredArgsConstructor;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Normalises operator transaction IDs and reserves them permanently per payment method.
 *
 * <p>An ID can be used by a payment only if it was never reserved, or if it is already
 * reserved by that same payment. Reservations are never deleted, so an ID stays unusable for
 * every other payment even after a correction, a rejection or a refund.</p>
 */
@Service
@RequiredArgsConstructor
public class OperatorTransactionIdService {

    /** Letters, digits and . - _ / ; 4 to 100 characters after normalisation. */
    private static final Pattern ALLOWED = Pattern.compile("^[A-Z0-9._/-]{4,100}$");

    static final String ALREADY_USED_MESSAGE = "This transaction ID has already been used.";

    private final OperatorTransactionIdReservationRepository reservationRepository;

    /** Trims, removes inner spaces and uppercases the ID. */
    public static String normalise(String operatorTransactionId) {

        if (operatorTransactionId == null) {
            return null;
        }

        return operatorTransactionId.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    /** Throws 400 when the normalised ID is missing or not in the accepted format. */
    public static String normaliseAndValidate(String operatorTransactionId) {

        String normalised = normalise(operatorTransactionId);

        if (normalised == null || normalised.isEmpty()) {
            throw new IllegalArgumentException("Operator transaction ID is required.");
        }

        if (!ALLOWED.matcher(normalised).matches()) {
            throw new IllegalArgumentException(
                    "The transaction ID must contain 4 to 100 letters, digits or . - _ / characters."
            );
        }

        return normalised;
    }

    /**
     * Reserves the ID for this payment, or confirms it is already reserved by this payment.
     * Throws 409 when another payment holds it, including when another request reserves it at
     * the same moment (the unique constraint decides, and the whole transaction rolls back).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void reserve(
            Payment payment,
            String normalisedOperatorTransactionId,
            OperatorTransactionIdSource source,
            User submittedBy) {

        Optional<OperatorTransactionIdReservation> existing =
                reservationRepository.findByPaymentMethodAndOperatorTransactionId(
                        payment.getPaymentMethod(),
                        normalisedOperatorTransactionId
                );

        if (existing.isPresent()) {

            if (existing.get().getPayment().getId().equals(payment.getId())) {
                return; // already reserved by this payment: nothing to add
            }

            throw new IllegalStateException(ALREADY_USED_MESSAGE);
        }

        try {
            reservationRepository.saveAndFlush(
                    OperatorTransactionIdReservation.create(
                            payment,
                            normalisedOperatorTransactionId,
                            source,
                            submittedBy
                    )
            );
        } catch (DataIntegrityViolationException exception) {
            // Another request reserved the same ID between the check and the insert.
            throw new IllegalStateException(ALREADY_USED_MESSAGE);
        }
    }

    /**
     * Reserves the operator transaction ID of a refund payout, for the payment's method.
     *
     * <p>Stricter than {@link #reserve}: an existing reservation is accepted only when it is the
     * REFUND_PAYOUT reservation of this same payment (a repeated completion). Any other existing
     * reservation, including this payment's own receipt ID or an administrator correction, is
     * refused with 409. Once reserved, the ID can never be accepted as proof for a payment.</p>
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void reserveRefundPayout(
            Payment payment,
            String normalisedOperatorTransactionId,
            User administrator) {

        Optional<OperatorTransactionIdReservation> existing =
                reservationRepository.findByPaymentMethodAndOperatorTransactionId(
                        payment.getPaymentMethod(),
                        normalisedOperatorTransactionId
                );

        if (existing.isPresent()) {

            boolean sameRefundPayout =
                    existing.get().getSource() == OperatorTransactionIdSource.REFUND_PAYOUT
                            && existing.get().getPayment().getId().equals(payment.getId());

            if (sameRefundPayout) {
                return;
            }

            throw new IllegalStateException(ALREADY_USED_MESSAGE);
        }

        try {
            reservationRepository.saveAndFlush(
                    OperatorTransactionIdReservation.create(
                            payment,
                            normalisedOperatorTransactionId,
                            OperatorTransactionIdSource.REFUND_PAYOUT,
                            administrator
                    )
            );
        } catch (DataIntegrityViolationException exception) {
            throw new IllegalStateException(ALREADY_USED_MESSAGE);
        }
    }
}
