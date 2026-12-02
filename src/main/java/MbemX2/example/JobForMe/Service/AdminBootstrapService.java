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

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Gives the platform its first administrator, because no endpoint can grant the ADMIN role.
 *
 * <p>Runs only at application start-up (no endpoint, never in tests), and only when the server's
 * environment sets ADMIN_EMAIL; there are no default credentials. An existing account is promoted
 * only when both its email and its verified phone number match ADMIN_EMAIL and
 * ADMIN_PHONE_NUMBER; otherwise the account is created with ADMIN_PASSWORD (8 to 72 characters).
 * An existing account keeps its password. Running it again changes nothing. Passwords are
 * never logged.</p>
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

    public enum Outcome { NOT_CONFIGURED, CREATED, PROMOTED, ALREADY_ADMIN, INVALID_SETTINGS }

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
            User user = existing.get();

            if (user.isAdministrator()) {
                log.info("Administrator bootstrap: {} is already an administrator.", email);
                return Outcome.ALREADY_ADMIN;
            }

            // Email addresses are not verified, so the email alone does not prove whose account this
            // is: someone could have registered first with the administrator's address. Phone numbers
            // are verified by SMS code at sign-up, so the account's phone must also match.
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

            user.grantAdministratorRole();
            userRepository.save(user);
            log.warn("Administrator bootstrap: {} is now an administrator (password unchanged).", email);
            return Outcome.PROMOTED;
        }

        String password = properties.password();

        if (password == null || password.length() < PASSWORD_MIN || password.length() > PASSWORD_MAX) {
            log.error("Administrator bootstrap: no account uses {}. Set ADMIN_PASSWORD (8 to 72 characters) "
                    + "to create it.", email);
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
}
