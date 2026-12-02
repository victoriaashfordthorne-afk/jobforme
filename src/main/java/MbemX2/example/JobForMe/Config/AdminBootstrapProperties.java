package MbemX2.example.JobForMe.Config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The first administrator account, created or promoted at start-up.
 *
 * <p>All values are empty by default and come from environment variables; no credential is
 * written in the code. Nothing happens while {@code email} is empty.</p>
 *
 * <pre>
 * ADMIN_EMAIL         email of the account to make administrator (required)
 * ADMIN_PHONE_NUMBER  phone number in international format, e.g. +2376XXXXXXXX (required: for an
 *                     existing account it must be that account's verified phone number)
 * ADMIN_PASSWORD      password, only used when the account does not exist yet (8 to 72 characters)
 * ADMIN_FULL_NAME     display name (new account only, default "Administrator")
 * </pre>
 */
@ConfigurationProperties(prefix = "app.admin.bootstrap")
public record AdminBootstrapProperties(
        String email,
        String password,
        String phoneNumber,
        String fullName
) {

    public boolean isConfigured() {
        return email != null && !email.isBlank();
    }
}
