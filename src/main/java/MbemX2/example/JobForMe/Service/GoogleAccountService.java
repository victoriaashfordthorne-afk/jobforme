package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.AccountStatus;
import MbemX2.example.JobForMe.exception.OperationForbiddenException;

import lombok.RequiredArgsConstructor;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Matches a verified Google identity to a JobForMe account.
 *
 * <p>Security rule: an account is never linked to Google only because the email addresses match.
 * JobForMe does not verify email addresses, so anybody could register with someone else's email;
 * linking on email alone would let the Google user into that account (or the reverse). A Google
 * identity signs in directly only when it is already linked to the account. When an unlinked
 * account uses the same email, the user must prove they own it (its JobForMe password) before
 * the link is made.</p>
 */
@Service
@RequiredArgsConstructor
public class GoogleAccountService {

    public enum Outcome {
        /** The Google identity is already linked: sign in. */
        LINKED_ACCOUNT,
        /** An unlinked account uses this email: ownership must be proven before linking. */
        LINK_REQUIRED,
        /** No account: a CUSTOMER account is created from the Google identity (no SMS step). */
        NEW_USER
    }

    public record Resolution(Outcome outcome, User user) {
    }

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    /** Read-only: never changes an account. */
    @Transactional(readOnly = true)
    public Resolution resolve(String googleSubject, String email) {

        if (googleSubject == null || googleSubject.isBlank()) {
            throw new IllegalArgumentException("Google account identifier is required.");
        }

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Verified Google email is required.");
        }

        User linked = userRepository.findByGoogleSubject(googleSubject).orElse(null);
        if (linked != null) {
            return new Resolution(Outcome.LINKED_ACCOUNT, linked);
        }

        User sameEmail = userRepository.findByEmailIgnoreCase(email.trim()).orElse(null);
        if (sameEmail != null) {
            return new Resolution(Outcome.LINK_REQUIRED, sameEmail);
        }

        return new Resolution(Outcome.NEW_USER, null);
    }

    /**
     * Creates the account of a new Google user, signed in by Google alone (no SMS step). Google has
     * verified the email; the account gets the CUSTOMER role only and no phone number or password.
     * Refused if the Google identity or the email is already used, so an existing account is never
     * taken over or duplicated (an existing email goes through the password link instead).
     */
    @Transactional
    public User createGoogleAccount(String googleSubject, String email, String fullName, String profilePhoto) {

        if (googleSubject == null || googleSubject.isBlank()) {
            throw new IllegalArgumentException("Google account identifier is required.");
        }

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Verified Google email is required.");
        }

        if (userRepository.findByGoogleSubject(googleSubject).isPresent()) {
            throw new IllegalStateException("This Google account is already linked to a JobForMe account.");
        }

        if (userRepository.existsByEmailIgnoreCase(email.trim())) {
            throw new IllegalStateException("An account already exists with this email address.");
        }

        return userRepository.save(User.createFromGoogle(fullName, email, googleSubject, profilePhoto));
    }

    /**
     * Links the Google identity to the account after its owner entered the account's password.
     *
     * @throws IllegalArgumentException     wrong password (400, counted by the caller)
     * @throws IllegalStateException        the account changed or cannot be linked this way (409)
     * @throws OperationForbiddenException  suspended account (403)
     */
    @Transactional
    public User linkAfterPasswordCheck(Long userId, String googleSubject, String googleEmail, String password) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException(
                        "Your Google sign-in has expired. Please sign in with Google again."));

        // The account must still be the one that was proposed for linking.
        if (user.getEmail() == null || !user.getEmail().equalsIgnoreCase(googleEmail.trim())) {
            throw new IllegalStateException(
                    "Your Google sign-in has expired. Please sign in with Google again.");
        }

        if (user.getGoogleSubject() != null && !user.getGoogleSubject().equals(googleSubject)) {
            throw new IllegalStateException(
                    "This account is already linked to another Google account.");
        }

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new OperationForbiddenException("Your account is suspended. Please contact support.");
        }

        if (!user.hasPassword()) {
            throw new IllegalStateException(
                    "This account has no password, so it cannot be linked here. Sign in with your usual method.");
        }

        if (password == null || password.isBlank() || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new IllegalArgumentException("Incorrect password.");
        }

        user.linkGoogleAccount(googleSubject);
        return userRepository.save(user);
    }
}
