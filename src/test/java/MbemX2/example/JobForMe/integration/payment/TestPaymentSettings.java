package MbemX2.example.JobForMe.integration.payment;

/**
 * TEST-ONLY payment settings for integration tests that create payments.
 *
 * <p>These are obviously fake values and exist only in tests. The real configuration is empty
 * until Mbemnova provides the official payment details; tests running with that real, empty
 * configuration check that payments are refused with 503. Every test class that uses these
 * settings declares the same properties, so Spring reuses one application context for them.</p>
 */
public final class TestPaymentSettings {

    public static final String ORANGE_ACCOUNT_NAME =
            "app.payments.manual.orange-money.account-name=TEST ONLY - not a real account";
    public static final String ORANGE_ACCOUNT_NUMBER =
            "app.payments.manual.orange-money.account-number=TEST-ONLY-1111";

    public static final String MTN_ACCOUNT_NAME =
            "app.payments.manual.mtn-mobile-money.account-name=TEST ONLY - not a real account";
    public static final String MTN_ACCOUNT_NUMBER =
            "app.payments.manual.mtn-mobile-money.account-number=TEST-ONLY-0000";
    public static final String MTN_INSTRUCTIONS_FR =
            "app.payments.manual.mtn-mobile-money.instructions-fr=Instructions de test uniquement.";
    public static final String MTN_INSTRUCTIONS_EN =
            "app.payments.manual.mtn-mobile-money.instructions-en=Test-only instructions.";

    private TestPaymentSettings() {
    }
}
