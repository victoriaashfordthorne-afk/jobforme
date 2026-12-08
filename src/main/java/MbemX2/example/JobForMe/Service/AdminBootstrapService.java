package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Config.AdminBootstrapProperties;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.AccountStatus;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Gives the platform its first administrator, because no endpoint can grant the ADMIN role.
 *
 * <p>Runs only at application start-up (no endpoint, never in tests), and only when the server's
 * environment sets ADMIN_EMAIL; there are no default credentials. An existing account is promoted
 * only when both its email and its verified phone number match ADMIN_EMAIL and
 * ADMIN_PHONE_NUMBER; otherwise the account is created with ADMIN_PASSWORD (8 to 72 characters).
 * An existing account keeps its password, unless ADMIN_RESET_PASSWORD=true is set for one start:
 * then its password is replaced by ADMIN_PASSWORD, again only if email and verified phone match.
 * Running it again changes nothing. Passwords and hashes are never logged.</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminBootstrapService {

    /** Same rules as registration (RegistrationRequestDto). */
    private static final Pattern PHONE = Pattern.compile("^\\+[1-9]\\d{7,14}$");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int PASSWORD_MIN = 8;
    private static final int PASSWORD_MAX = 72;

    public enum Outcome { NOT_CONFIGURED, CREATED, PROMOTED, ALREADY_ADMIN, PASSWORD_RESET, INVALID_SETTINGS }

    private final AdminBootstrapProperties properties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public Outcome bootstrap() {

        if (!properties.isConfigured()) {
            log.info("Administrator bootstrap: ADMIN_EMAIL is not set, nothing to do.");
            return Outcome.NOT_CONFIGURED;
        }

        String email = properties.email().trim();

        if (!EMAIL.matcher(email).matches() || email.length() > 150) {
            log.error("Administrator bootstrap: ADMIN_EMAIL is not a valid email address.");
            return Outcome.INVALID_SETTINGS;
        }

        String phoneNumber = properties.phoneNumber() == null ? null : properties.phoneNumber().replace(" ", "");

        Optional<User> existing = userRepository.findByEmailIgnoreCase(email);

        if (existing.isPresent()) {
            return existingAccount(existing.get(), email, phoneNumber);
        }

        String password = properties.password();
        String problem = passwordProblem(password);

        if (problem != null) {
            log.error("Administrator bootstrap: no account uses {}. ADMIN_PASSWORD {}; nothing was created.",
                    email, problem);
            return Outcome.INVALID_SETTINGS;
        }

        if (phoneNumber == null || !PHONE.matcher(phoneNumber).matches()) {
            log.error("Administrator bootstrap: no account uses {}. Set ADMIN_PHONE_NUMBER in international "
                    + "format (for example +2376XXXXXXXX) to create it.", email);
            return Outcome.INVALID_SETTINGS;
        }

        if (userRepository.existsByPhoneNumber(phoneNumber)) {
            log.error("Administrator bootstrap: ADMIN_PHONE_NUMBER already belongs to another account. "
                    + "Use that account's email as ADMIN_EMAIL, or another phone number.");
            return Outcome.INVALID_SETTINGS;
        }

        String fullName = properties.fullName() == null || properties.fullName().isBlank()
                ? "Administrator"
                : properties.fullName().trim();

        User admin = User.createCustomer(fullName, phoneNumber, email);
        admin.updatePasswordHash(passwordEncoder.encode(password));
        admin.grantAdministratorRole();
        userRepository.save(admin);

        log.warn("Administrator bootstrap: administrator account {} created.", email);
        return Outcome.CREATED;
    }

    /**
     * An account already uses ADMIN_EMAIL. Without ADMIN_RESET_PASSWORD an administrator is left as it
     * is (phone not required, as before). Promoting the account or replacing its password requires
     * the account's verified phone number to match ADMIN_PHONE_NUMBER, because email addresses are
     * not verified: someone could have registered first with the administrator's address.
     */
    private Outcome existingAccount(User user, String email, String phoneNumber) {

        boolean reset = properties.resetPassword();

        if (user.isAdministrator() && !reset) {
            warnIfPasswordDiffers(user, email);
            log.info("Administrator bootstrap: {} is already an administrator.", email);
            return Outcome.ALREADY_ADMIN;
        }

        if (phoneNumber == null || !phoneNumber.equals(user.getPhoneNumber())) {
            log.error("Administrator bootstrap: an account uses {} but its phone number is not ADMIN_PHONE_NUMBER. "
                    + "Nothing was changed. Set ADMIN_PHONE_NUMBER to that account's verified phone number "
                    + "if it is yours.", email);
            return Outcome.INVALID_SETTINGS;
        }

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            log.error("Administrator bootstrap: the account {} is suspended. Nothing was changed.", email);
            return Outcome.INVALID_SETTINGS;
        }

        String password = properties.password();
        if (reset) {
            String problem = passwordProblem(password);
            if (problem != null) {
                log.error("Administrator bootstrap: ADMIN_RESET_PASSWORD is set but ADMIN_PASSWORD {}. "
                        + "Nothing was changed.", problem);
                return Outcome.INVALID_SETTINGS;
            }
        }

        boolean promoted = false;
        if (!user.isAdministrator()) {
            user.grantAdministratorRole();
            promoted = true;
        }

        if (reset) {
            if (user.hasPassword() && passwordEncoder.matches(password, user.getPasswordHash())) {
                log.warn("Administrator bootstrap: ADMIN_RESET_PASSWORD is set, but {} already has this password. "
                        + "Remove ADMIN_RESET_PASSWORD and ADMIN_PASSWORD now.", email);
            } else {
                user.updatePasswordHash(passwordEncoder.encode(password));
                userRepository.save(user);
                log.warn("Administrator bootstrap: the password of {} was replaced from ADMIN_PASSWORD "
                        + "(ADMIN_RESET_PASSWORD). Remove ADMIN_RESET_PASSWORD and ADMIN_PASSWORD now.", email);
                return Outcome.PASSWORD_RESET;
            }
        }

        if (promoted) {
            userRepository.save(user);
            log.warn("Administrator bootstrap: {} is now an administrator (password unchanged).", email);
            return Outcome.PROMOTED;
        }

        return Outcome.ALREADY_ADMIN;
    }

    /** Explains, without revealing anything, that ADMIN_PASSWORD is not this account's password. */
    private void warnIfPasswordDiffers(User user, String email) {
        String password = properties.password();
        if (password == null || password.isEmpty() || !user.hasPassword()) {
            return;
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            log.warn("Administrator bootstrap: ADMIN_PASSWORD is NOT the current password of {}. It is only used "
                    + "to create the account; the existing password was kept. To replace it, also set "
                    + "ADMIN_RESET_PASSWORD=true for one start; otherwise remove ADMIN_PASSWORD.", email);
        }
    }

    /**
     * Why ADMIN_PASSWORD cannot be used, or null when it can. Hidden characters are refused instead
     * of being hashed silently: a password stored with a trailing space, quotes or a line break can
     * never be typed at the login form.
     */
    static String passwordProblem(String password) {
        if (password == null || password.isEmpty()) {
            return "is not set";
        }
        if (!password.equals(password.strip())) {
            return "starts or ends with a space or line break";
        }
        if (password.chars().anyMatch(Character::isISOControl)) {
            return "contains a line break, tab or other control character";
        }
        if (password.length() >= 2
                && ((password.startsWith("\"") && password.endsWith("\""))
                || (password.startsWith("'") && password.endsWith("'")))) {
            return "is wrapped in quotes (enter the value without quotes)";
        }
        if (password.length() < PASSWORD_MIN || password.length() > PASSWORD_MAX) {
            return "must contain 8 to 72 characters";
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > PASSWORD_MAX) {
            return "is longer than 72 bytes (BCrypt limit)";
        }
        return null;
    }
}
