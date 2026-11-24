package MbemX2.example.JobForMe.Repository;

import MbemX2.example.JobForMe.Entity.OperatorTransactionIdReservation;
import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.enums.PaymentMethod;

import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Insert-and-read only: reservations are permanent, so this repository deliberately exposes no
 * delete or update method.
 */
public interface OperatorTransactionIdReservationRepository
        extends Repository<OperatorTransactionIdReservation, Long> {

    OperatorTransactionIdReservation saveAndFlush(OperatorTransactionIdReservation reservation);

    Optional<OperatorTransactionIdReservation> findByPaymentMethodAndOperatorTransactionId(
            PaymentMethod paymentMethod,
            String operatorTransactionId
    );

    List<OperatorTransactionIdReservation> findByPaymentOrderByCreatedAtAsc(Payment payment);

    long count();
}
