package MbemX2.example.JobForMe.Service;




import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GoogleAccountService {

    private final UserRepository userRepository;

    @Transactional
    public User findOrLinkExistingAccount(
            String googleSubject,
            String email
    ) {

        if (googleSubject == null || googleSubject.isBlank()) {
            throw new IllegalArgumentException(
                    "Google account identifier is required."
            );
        }

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException(
                    "Verified Google email is required."
            );
        }

        // First, check whether this Google account is already linked.
        User existingGoogleUser = userRepository
                .findByGoogleSubject(googleSubject)
                .orElse(null);

        if (existingGoogleUser != null) {
            return existingGoogleUser;
        }

        // Otherwise, check whether an account already uses this email.
        User existingEmailUser = userRepository
                .findByEmailIgnoreCase(email)
                .orElse(null);

        if (existingEmailUser != null) {

            existingEmailUser.linkGoogleAccount(googleSubject);

            return userRepository.save(existingEmailUser);
        }

        // No existing account: phone verification is still required.
        return null;
    }
}
