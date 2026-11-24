package MbemX2.example.JobForMe.Security;




import lombok.RequiredArgsConstructor;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CurrentUserService {

    public UserPrincipal getCurrentUser() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null ||
                !authentication.isAuthenticated() ||
                !(authentication.getPrincipal() instanceof UserPrincipal userPrincipal)) {

            throw new AuthenticationCredentialsNotFoundException(
                    "No authenticated user was found."
            );
        }

        return userPrincipal;
    }

    public Long getCurrentUserId() {
        return getCurrentUser().getUserId();
    }

    public String getCurrentPhoneNumber() {
        return getCurrentUser().getPhoneNumber();
    }
}
