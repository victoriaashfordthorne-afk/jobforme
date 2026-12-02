package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Entity.Job;
import MbemX2.example.JobForMe.Entity.JobApplication;
import MbemX2.example.JobForMe.Entity.Mission;
import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.RefundRequest;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.enums.NotificationType;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Every notification text of the platform, in one place.
 *
 * <p>Each event has a stable message key and named parameters. The French text is stored with
 * the notification (French is the default language). The English templates are kept here so a
 * client, or a later API version, can show the same notification in English with
 * {@link #render(String, Map, Locale)}. To add a language, add one template per key.</p>
 *
 * <p>Payment and refund texts never claim more than what happened: approving a refund does not
 * say the money was sent; only completion does.</p>
 */
public final class NotificationMessages {

    /** notifications.message is varchar(500). */
    static final int MAX_LENGTH = 500;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    // Keys
    public static final String APPLICATION_RECEIVED = "application.received";
    public static final String APPLICATION_ACCEPTED = "application.accepted";
    public static final String APPLICATION_REJECTED = "application.rejected";
    public static final String APPLICATION_REFUNDED = "application.refunded";
    public static final String MISSION_CREATED = "mission.created";
    public static final String MISSION_STARTED = "mission.started";
    public static final String MISSION_COMPLETION_CONFIRMED = "mission.completionConfirmed";
    public static final String MISSION_COMPLETED = "mission.completed";
    public static final String MISSION_CANCELLATION_REQUESTED = "mission.cancellationRequested";
    public static final String MISSION_CANCELLATION_APPROVED = "mission.cancellationApproved";
    public static final String MISSION_CANCELLATION_DECLINED = "mission.cancellationDeclined";
    public static final String PAYMENT_CONFIRMED = "payment.confirmed";
    public static final String PAYMENT_REJECTED = "payment.rejected";
    public static final String REFUND_APPROVED = "refund.approved";
    public static final String REFUND_REJECTED = "refund.rejected";
    public static final String REFUND_CANCELLED = "refund.cancelled";
    public static final String REFUND_COMPLETED = "refund.completed";
    public static final String REFUND_COMPLETED_NEGATIVE = "refund.completedNegativeBalance";
    public static final String ACCOUNT_SUSPENDED = "account.suspended";
    public static final String ACCOUNT_SUSPENDED_UNTIL = "account.suspendedUntil";
    public static final String ACCOUNT_REACTIVATED = "account.reactivated";

    private static final Map<String, String> FR = Map.ofEntries(
            Map.entry(APPLICATION_RECEIVED,
                    "{provider} a postulé à votre offre « {job} »."),
            Map.entry(APPLICATION_ACCEPTED,
                    "Votre candidature pour « {job} » a été acceptée."),
            Map.entry(APPLICATION_REJECTED,
                    "Votre candidature pour « {job} » n’a pas été retenue."),
            Map.entry(APPLICATION_REFUNDED,
                    "L’offre « {job} » a été retirée. Votre candidature a été clôturée et {credits} crédit(s) vous ont été rendus."),
            Map.entry(MISSION_CREATED,
                    "Une mission a été créée pour « {job} ». Vous pouvez la démarrer avec le client."),
            Map.entry(MISSION_STARTED,
                    "{actor} a démarré la mission « {job} »."),
            Map.entry(MISSION_COMPLETION_CONFIRMED,
                    "{actor} a confirmé la fin de la mission « {job} ». Confirmez à votre tour pour la clôturer."),
            Map.entry(MISSION_COMPLETED,
                    "La mission « {job} » est terminée. Vous pouvez maintenant laisser un avis."),
            Map.entry(MISSION_CANCELLATION_REQUESTED,
                    "{actor} demande l’annulation de la mission « {job} ». Motif : {reason}"),
            Map.entry(MISSION_CANCELLATION_APPROVED,
                    "Votre demande d’annulation de la mission « {job} » a été acceptée."),
            Map.entry(MISSION_CANCELLATION_DECLINED,
                    "Votre demande d’annulation de la mission « {job} » a été refusée."),
            Map.entry(PAYMENT_CONFIRMED,
                    "Votre paiement {reference} a été confirmé. {credits} crédit(s) ont été ajoutés à votre solde."),
            Map.entry(PAYMENT_REJECTED,
                    "Votre paiement {reference} n’a pas pu être confirmé. Motif : {reason}"),
            Map.entry(REFUND_APPROVED,
                    "Votre demande de remboursement pour le paiement {reference} a été approuvée. Le remboursement vous sera envoyé ; vous serez prévenu dès qu’il aura été effectué. Motif : {reason}"),
            Map.entry(REFUND_REJECTED,
                    "Votre demande de remboursement pour le paiement {reference} a été refusée. Motif : {reason}"),
            Map.entry(REFUND_CANCELLED,
                    "Le remboursement approuvé pour le paiement {reference} a été annulé. Aucun montant ne vous a été envoyé et vos crédits n’ont pas changé. Motif : {reason}"),
            Map.entry(REFUND_COMPLETED,
                    "Le remboursement de {amount} {currency} pour le paiement {reference} a été effectué (référence opérateur {payoutId}). {credits} crédit(s) ont été retirés de votre solde, qui est maintenant de {balance}."),
            Map.entry(REFUND_COMPLETED_NEGATIVE,
                    "Le remboursement de {amount} {currency} pour le paiement {reference} a été effectué (référence opérateur {payoutId}). {credits} crédit(s) ont été retirés de votre solde, qui est maintenant de {balance}. Votre solde est négatif : rechargez des crédits pour pouvoir postuler à nouveau."),
            Map.entry(ACCOUNT_SUSPENDED,
                    "Votre compte a été suspendu. Motif : {reason}"),
            Map.entry(ACCOUNT_SUSPENDED_UNTIL,
                    "Votre compte a été suspendu jusqu’au {until}. Motif : {reason}"),
            Map.entry(ACCOUNT_REACTIVATED,
                    "Votre compte a été réactivé.")
    );

    private static final Map<String, String> EN = Map.ofEntries(
            Map.entry(APPLICATION_RECEIVED, "{provider} applied to your job “{job}”."),
            Map.entry(APPLICATION_ACCEPTED, "Your application for “{job}” was accepted."),
            Map.entry(APPLICATION_REJECTED, "Your application for “{job}” was not selected."),
            Map.entry(APPLICATION_REFUNDED,
                    "The job “{job}” was removed. Your application was closed and {credits} credit(s) were returned to you."),
            Map.entry(MISSION_CREATED, "A mission was created for “{job}”. You can start it with the customer."),
            Map.entry(MISSION_STARTED, "{actor} started the mission “{job}”."),
            Map.entry(MISSION_COMPLETION_CONFIRMED,
                    "{actor} confirmed that the mission “{job}” is finished. Confirm too to close it."),
            Map.entry(MISSION_COMPLETED, "The mission “{job}” is complete. You can now leave a review."),
            Map.entry(MISSION_CANCELLATION_REQUESTED,
                    "{actor} asked to cancel the mission “{job}”. Reason: {reason}"),
            Map.entry(MISSION_CANCELLATION_APPROVED, "Your request to cancel the mission “{job}” was accepted."),
            Map.entry(MISSION_CANCELLATION_DECLINED, "Your request to cancel the mission “{job}” was declined."),
            Map.entry(PAYMENT_CONFIRMED,
                    "Your payment {reference} was confirmed. {credits} credit(s) were added to your balance."),
            Map.entry(PAYMENT_REJECTED, "Your payment {reference} could not be confirmed. Reason: {reason}"),
            Map.entry(REFUND_APPROVED,
                    "Your refund request for payment {reference} was approved. The money will be sent to you; you will be told once it has been sent. Reason: {reason}"),
            Map.entry(REFUND_REJECTED, "Your refund request for payment {reference} was rejected. Reason: {reason}"),
            Map.entry(REFUND_CANCELLED,
                    "The approved refund for payment {reference} was cancelled. No money was sent and your credits did not change. Reason: {reason}"),
            Map.entry(REFUND_COMPLETED,
                    "The refund of {amount} {currency} for payment {reference} was sent (operator reference {payoutId}). {credits} credit(s) were removed from your balance, which is now {balance}."),
            Map.entry(REFUND_COMPLETED_NEGATIVE,
                    "The refund of {amount} {currency} for payment {reference} was sent (operator reference {payoutId}). {credits} credit(s) were removed from your balance, which is now {balance}. Your balance is negative: buy credits to apply for jobs again."),
            Map.entry(ACCOUNT_SUSPENDED, "Your account was suspended. Reason: {reason}"),
            Map.entry(ACCOUNT_SUSPENDED_UNTIL, "Your account was suspended until {until}. Reason: {reason}"),
            Map.entry(ACCOUNT_REACTIVATED, "Your account was reactivated.")
    );

    private NotificationMessages() {
    }

    // ---------------------------------------------------------------- applications

    public static NotificationText applicationReceived(JobApplication application) {
        return text(NotificationType.NEW_APPLICATION, APPLICATION_RECEIVED,
                "provider", application.getProviderProfile().getUser().getFullName(),
                "job", application.getJob().getTitle());
    }

    public static NotificationText applicationAccepted(JobApplication application) {
        return text(NotificationType.APPLICATION_ACCEPTED, APPLICATION_ACCEPTED,
                "job", application.getJob().getTitle());
    }

    public static NotificationText applicationRejected(JobApplication application) {
        return text(NotificationType.APPLICATION_REJECTED, APPLICATION_REJECTED,
                "job", application.getJob().getTitle());
    }

    public static NotificationText applicationRefunded(Job job, int credits) {
        return text(NotificationType.GENERAL, APPLICATION_REFUNDED,
                "job", job.getTitle(), "credits", String.valueOf(credits));
    }

    /** Description of the REFUND ledger entry (not a notification). */
    public static String refundLedgerDescription(Job job, int credits) {
        return limit(credits + " crédit(s) rendu(s) : l’offre #" + job.getId() + " « " + job.getTitle()
                + " » a été retirée.");
    }

    // ---------------------------------------------------------------- missions

    public static NotificationText missionCreated(Mission mission) {
        return text(NotificationType.NEW_MISSION, MISSION_CREATED, "job", jobTitle(mission));
    }

    public static NotificationText missionStarted(Mission mission, User actor) {
        return text(NotificationType.MISSION_UPDATED, MISSION_STARTED,
                "actor", actor.getFullName(), "job", jobTitle(mission));
    }

    public static NotificationText missionCompletionConfirmed(Mission mission, User actor) {
        return text(NotificationType.MISSION_UPDATED, MISSION_COMPLETION_CONFIRMED,
                "actor", actor.getFullName(), "job", jobTitle(mission));
    }

    public static NotificationText missionCompleted(Mission mission) {
        return text(NotificationType.MISSION_COMPLETED, MISSION_COMPLETED, "job", jobTitle(mission));
    }

    public static NotificationText missionCancellationRequested(Mission mission, User actor, String reason) {
        return text(NotificationType.CANCELLATION_REQUEST, MISSION_CANCELLATION_REQUESTED,
                "actor", actor.getFullName(), "job", jobTitle(mission), "reason", reason);
    }

    public static NotificationText missionCancellationReviewed(Mission mission, boolean approved) {
        return text(NotificationType.MISSION_UPDATED,
                approved ? MISSION_CANCELLATION_APPROVED : MISSION_CANCELLATION_DECLINED,
                "job", jobTitle(mission));
    }

    // ---------------------------------------------------------------- payments

    public static NotificationText paymentConfirmed(Payment payment) {
        return text(NotificationType.PAYMENT_SUCCESSFUL, PAYMENT_CONFIRMED,
                "reference", payment.getTransactionReference(),
                "credits", String.valueOf(payment.getCreditsToReceive()));
    }

    public static NotificationText paymentRejected(Payment payment, String reason) {
        return text(NotificationType.GENERAL, PAYMENT_REJECTED,
                "reference", payment.getTransactionReference(), "reason", reason);
    }

    // ---------------------------------------------------------------- refunds

    public static NotificationText refundApproved(RefundRequest refund) {
        return text(NotificationType.GENERAL, REFUND_APPROVED,
                "reference", reference(refund), "reason", refund.getAdminResponse());
    }

    public static NotificationText refundRejected(RefundRequest refund) {
        return text(NotificationType.GENERAL, REFUND_REJECTED,
                "reference", reference(refund), "reason", refund.getAdminResponse());
    }

    public static NotificationText refundCancelled(RefundRequest refund) {
        return text(NotificationType.GENERAL, REFUND_CANCELLED,
                "reference", reference(refund), "reason", refund.getCancellationReason());
    }

    public static NotificationText refundCompleted(RefundRequest refund, int creditsReversed, int balanceAfter) {
        return text(NotificationType.GENERAL, balanceAfter < 0 ? REFUND_COMPLETED_NEGATIVE : REFUND_COMPLETED,
                "amount", refund.getRefundedAmount().toPlainString(),
                "currency", refund.getRefundedCurrency(),
                "reference", reference(refund),
                "payoutId", refund.getRefundOperatorTransactionId(),
                "credits", String.valueOf(creditsReversed),
                "balance", String.valueOf(balanceAfter));
    }

    // ---------------------------------------------------------------- accounts

    public static NotificationText accountSuspended(String reason, LocalDateTime until) {
        return until == null
                ? text(NotificationType.ACCOUNT_SUSPENDED, ACCOUNT_SUSPENDED, "reason", reason)
                : text(NotificationType.ACCOUNT_SUSPENDED, ACCOUNT_SUSPENDED_UNTIL,
                        "reason", reason, "until", until.format(DATE));
    }

    public static NotificationText accountReactivated() {
        return text(NotificationType.GENERAL, ACCOUNT_REACTIVATED);
    }

    // ---------------------------------------------------------------- rendering

    /**
     * The text of {@code key} in the given language (French when the language is not available),
     * with its parameters filled in. Limited to {@value #MAX_LENGTH} characters.
     */
    public static String render(String key, Map<String, String> params, Locale locale) {
        Map<String, String> templates = locale != null && "en".equals(locale.getLanguage()) ? EN : FR;
        String template = templates.get(key);

        if (template == null) {
            throw new IllegalArgumentException("Unknown notification key: " + key);
        }

        String result = template;
        if (params != null) {
            for (Map.Entry<String, String> param : params.entrySet()) {
                result = result.replace("{" + param.getKey() + "}", param.getValue() == null ? "" : param.getValue());
            }
        }

        return limit(result);
    }

    /** The keys known in a language; used by tests to check every language is complete. */
    static java.util.Set<String> keys(Locale locale) {
        return ("en".equals(locale.getLanguage()) ? EN : FR).keySet();
    }

    private static NotificationText text(NotificationType type, String key, String... nameValuePairs) {
        Map<String, String> params = new LinkedHashMap<>();
        for (int i = 0; i < nameValuePairs.length; i += 2) {
            String value = nameValuePairs[i + 1];
            params.put(nameValuePairs[i], value == null ? "" : value.trim());
        }

        return new NotificationText(type, key, Map.copyOf(params), render(key, params, Locale.FRENCH));
    }

    private static String jobTitle(Mission mission) {
        return mission.getApplication().getJob().getTitle();
    }

    private static String reference(RefundRequest refund) {
        return refund.getPayment().getTransactionReference();
    }

    private static String limit(String message) {
        return message.length() <= MAX_LENGTH ? message : message.substring(0, MAX_LENGTH - 1) + "…";
    }
}
