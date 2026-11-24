package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Entity.Payment;

/**
 * French notification texts for payment events (the platform's default language).
 *
 * <p>All payment texts are built here so that step 6 can store a message key and parameters
 * next to them and introduce English without touching the payment services.</p>
 */
final class PaymentNotificationMessages {

    private static final int MAX_LENGTH = 500; // notifications.message is varchar(500)

    private PaymentNotificationMessages() {
    }

    static String paymentConfirmed(Payment payment) {
        return limit("Votre paiement " + payment.getTransactionReference()
                + " a été confirmé. " + payment.getCreditsToReceive()
                + " crédit(s) ont été ajoutés à votre solde.");
    }

    static String paymentRejected(Payment payment, String reason) {
        return limit("Votre paiement " + payment.getTransactionReference()
                + " n’a pas pu être confirmé. Motif : " + reason);
    }

    private static String limit(String message) {
        return message.length() <= MAX_LENGTH ? message : message.substring(0, MAX_LENGTH - 1) + "…";
    }
}
