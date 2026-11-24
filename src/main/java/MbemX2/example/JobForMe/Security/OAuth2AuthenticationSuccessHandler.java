
package MbemX2.example.JobForMe.Security;

import MbemX2.example.JobForMe.Dto.Auth.AuthenticationResponseDto;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Service.GoogleAccountService;
import MbemX2.example.JobForMe.enums.AccountStatus;

import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class OAuth2AuthenticationSuccessHandler
        implements AuthenticationSuccessHandler {

    private static final String GOOGLE_SUBJECT = "PENDING_GOOGLE_SUBJECT";
    private static final String GOOGLE_EMAIL = "PENDING_GOOGLE_EMAIL";
    private static final String GOOGLE_NAME = "PENDING_GOOGLE_NAME";
    private static final String GOOGLE_PHOTO = "PENDING_GOOGLE_PHOTO";

    private final GoogleAccountService googleAccountService;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final ObjectMapper objectMapper;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException, ServletException {

        OAuth2User oauth2User = (OAuth2User) authentication.getPrincipal();

        // Retrieve verified Google identity information.
        String googleSubject = oauth2User.getAttribute("sub");
        String email = oauth2User.getAttribute("email");
        String fullName = oauth2User.getAttribute("name");
        String profilePhoto = oauth2User.getAttribute("picture");

        Boolean emailVerified = oauth2User.getAttribute("email_verified");

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        // Validate Google's identity information.
        if (googleSubject == null || googleSubject.isBlank()
                || email == null || email.isBlank()
                || !Boolean.TRUE.equals(emailVerified)) {

            response.setStatus(HttpStatus.UNAUTHORIZED.value());

            objectMapper.writeValue(
                    response.getWriter(),
                    Map.of(
                            "status", "GOOGLE_VERIFICATION_FAILED",
                            "message", "Google identity or email verification failed."
                    )
            );

            return;
        }

        // Find an existing account or link an existing email account.
        User user = googleAccountService.findOrLinkExistingAccount(
                googleSubject,
                email
        );

        // A new Google user must verify their phone first.
        if (user == null) {

            HttpSession session = request.getSession(true);

            // Store temporary Google information in one session.
            session.setAttribute(GOOGLE_SUBJECT, googleSubject);
            session.setAttribute(GOOGLE_EMAIL, email);
            session.setAttribute(GOOGLE_NAME, fullName);
            session.setAttribute(GOOGLE_PHOTO, profilePhoto);

            response.setStatus(HttpStatus.ACCEPTED.value());

            Map<String, Object> result = new LinkedHashMap<>();

            result.put("status", "PHONE_VERIFICATION_REQUIRED");
            result.put(
                    "message",
                    "Verify your phone number to complete registration."
            );
            result.put("email", email);
            result.put("fullName", fullName);
            result.put("profilePhoto", profilePhoto);

            objectMapper.writeValue(response.getWriter(), result);

            return;
        }

        // Do not authenticate suspended accounts.
        if (user.getAccountStatus() != AccountStatus.ACTIVE) {

            response.setStatus(HttpStatus.FORBIDDEN.value());

            objectMapper.writeValue(
                    response.getWriter(),
                    Map.of(
                            "status", "ACCOUNT_SUSPENDED",
                            "message", "Your JobForMe account is suspended."
                    )
            );

            return;
        }

        // Generate JobForMe's own JWT.
        Set<String> roles = user.getRoles().stream()
                .map(Enum::name)
                .collect(Collectors.toSet());

        String accessToken = jwtService.generateToken(
                user.getId(),
                user.getPhoneNumber(),
                roles
        );

        AuthenticationResponseDto authResponse =
                new AuthenticationResponseDto(
                        accessToken,
                        "Bearer",
                        jwtProperties.expirationMs(),
                        user.getId(),
                        user.getFullName(),
                        user.getPhoneNumber(),
                        user.getEmail(),
                        roles
                );

        // Return successful authentication.
        response.setStatus(HttpStatus.OK.value());

        objectMapper.writeValue(
                response.getWriter(),
                authResponse
        );

        // Remove the temporary OAuth2 session after successful login.
        HttpSession session = request.getSession(false);

        if (session != null) {
            session.invalidate();
        }
    }
}
