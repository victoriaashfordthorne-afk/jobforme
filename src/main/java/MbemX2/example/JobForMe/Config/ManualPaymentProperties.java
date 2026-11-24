package MbemX2.example.JobForMe.Config;

import MbemX2.example.JobForMe.enums.PaymentMethod;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Official payment details for manual Mobile Money payments.
 *
 * <p>All values are empty by default. They must come from the platform owner (Mbemnova) and be
 * supplied through configuration (environment variables); they are never written in the code.
 * A method stays unavailable until both its account name and account number are set.</p>
 *
 * <pre>
 * app.payments.manual.mtn-mobile-money.account-name / account-number / instructions-fr / instructions-en
 * app.payments.manual.orange-money.account-name / account-number / instructions-fr / instructions-en
 * </pre>
 */
@ConfigurationProperties(prefix = "app.payments.manual")
public record ManualPaymentProperties(
        MethodDetails mtnMobileMoney,
        MethodDetails orangeMoney
) {

    /** Details for one payment method. Any value may be missing (null or blank). */
    public record MethodDetails(
            String accountName,
            String accountNumber,
            String instructionsFr,
            String instructionsEn
    ) {

        public boolean isConfigured() {
            return hasText(accountName) && hasText(accountNumber);
        }
    }

    /** The configured details for a method, or null when nothing is configured. */
    public MethodDetails detailsFor(PaymentMethod paymentMethod) {

        if (paymentMethod == null) {
            return null;
        }

        return switch (paymentMethod) {
            case MTN_MOBILE_MONEY -> mtnMobileMoney;
            case ORANGE_MONEY -> orangeMoney;
        };
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
