package MbemX2.example.JobForMe.Config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

/**
 * The first administrator account, created or promoted at start-up.
 *
 * <p>All values are empty by default and come from environment variables; no credential is
 * written in the code. Nothing happens while {@code email} is empty.</p>
 *
 * <pre>
 * ADMIN_EMAIL            email of the account to make administrator (required)
 * ADMIN_PHONE_NUMBER     phone number in international format, e.g. +2376XXXXXXXX (required: for an
 *                        existing account it must be that account's verified phone number)
 * ADMIN_PASSWORD         password of a new account (8 to 72 characters, no surrounding spaces,
 *                        quotes or line breaks); for an existing account only used with
 *                        ADMIN_RESET_PASSWORD
 * ADMIN_FULL_NAME        display name (new account only, default "Administrator")
 * ADMIN_RESET_PASSWORD   true = replace the existing administrator's password with ADMIN_PASSWORD
 *                        at the next start (email AND verified phone must match). One-time use:
 *                        remove it, and ADMIN_PASSWORD, afterwards.
 * </pre>
 */
@ConfigurationProperties(prefix = "app.admin.bootstrap")
public record AdminBootstrapProperties(
        String email,
        String password,
        String phoneNumber,
        String fullName,
        boolean resetPassword
) {

    @ConstructorBinding
    public AdminBootstrapProperties {
    }

    /** Without a password reset (the usual case). */
    public AdminBootstrapProperties(String email, String password, String phoneNumber, String fullName) {
        this(email, password, phoneNumber, fullName, false);
    }

    public boolean isConfigured() {
        return email != null && !email.isBlank();
    }
}
