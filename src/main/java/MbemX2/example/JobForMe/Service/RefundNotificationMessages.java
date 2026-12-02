package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.RefundRequest;

/**
 * French notification texts for refund events (the platform's default language). Kept in one
 * place so that message keys and English can be added later without touching RefundService.
 *
 * <p>Approval never says the money was refunded: only completion does, once an administrator
 * has recorded the operator transaction ID of the money sent back.</p>
 */
final class RefundNotificationMessages {

    private static final int MAX_LENGTH = 500; // notifications.message is varchar(500)

    private RefundNotificationMessages() {
    }

    static String approved(RefundRequest refund) {
        return limit("Votre demande de remboursement pour le paiement " + reference(refund)
                + " a été approuvée. Le remboursement vous sera envoyé ; vous serez prévenu dès qu’il aura été effectué."
                + " Motif : " + refund.getAdminResponse());
    }

    static String rejected(RefundRequest refund) {
        return limit("Votre demande de remboursement pour le paiement " + reference(refund)
                + " a été refusée. Motif : " + refund.getAdminResponse());
    }

    static String cancelled(RefundRequest refund) {
        return limit("Le remboursement approuvé pour le paiement " + reference(refund)
                + " a été annulé. Aucun montant ne vous a été envoyé et vos crédits n’ont pas changé. Motif : "
                + refund.getCancellationReason());
    }

    static String completed(RefundRequest refund, int creditsReversed, int balanceAfter) {
        String message = "Le remboursement de " + refund.getRefundedAmount().toPlainString() + " "
                + refund.getRefundedCurrency() + " pour le paiement " + reference(refund)
                + " a été effectué (référence opérateur " + refund.getRefundOperatorTransactionId() + "). "
                + creditsReversed + " crédit(s) ont été retirés de votre solde, qui est maintenant de "
                + balanceAfter + ".";

        if (balanceAfter < 0) {
            message += " Votre solde est négatif : rechargez des crédits pour pouvoir postuler à nouveau.";
        }

        return limit(message);
    }

    private static String reference(RefundRequest refund) {
        Payment payment = refund.getPayment();
        return payment.getTransactionReference();
    }

    private static String limit(String message) {
        return message.length() <= MAX_LENGTH ? message : message.substring(0, MAX_LENGTH - 1) + "…";
    }
}
