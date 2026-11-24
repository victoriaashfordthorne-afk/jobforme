
package MbemX2.example.JobForMe.Security;

import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

@Service
public class CustomOAuth2UserService extends DefaultOAuth2UserService {

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest)
            throws OAuth2AuthenticationException {

        String registrationId = userRequest
                .getClientRegistration()
                .getRegistrationId();

        if (!"google".equalsIgnoreCase(registrationId)) {
            throw authenticationError(
                    "Unsupported OAuth2 authentication provider."
            );
        }

        OAuth2User oauth2User;

        try {
            oauth2User = super.loadUser(userRequest);
        } catch (IllegalArgumentException exception) {
            throw authenticationError(
                    "Google did not provide a valid account identifier."
            );
        }

        String googleSubject = oauth2User.getAttribute("sub");
        String email = oauth2User.getAttribute("email");
        Boolean emailVerified = oauth2User.getAttribute("email_verified");

        if (googleSubject == null || googleSubject.isBlank()) {
            throw authenticationError(
                    "Google did not provide a valid account identifier."
            );
        }

        if (email == null || email.isBlank()) {
            throw authenticationError(
                    "Your Google account does not provide an email address."
            );
        }

        if (!Boolean.TRUE.equals(emailVerified)) {
            throw authenticationError(
                    "Your Google email address must be verified."
            );
        }

        return oauth2User;
    }

    private OAuth2AuthenticationException authenticationError(String message) {
        OAuth2Error error = new OAuth2Error(
                "invalid_google_account",
                message,
                null
        );

        return new OAuth2AuthenticationException(error);
    }
}
