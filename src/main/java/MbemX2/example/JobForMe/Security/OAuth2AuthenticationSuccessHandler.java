
package MbemX2.example.JobForMe.Security;

import MbemX2.example.JobForMe.Dto.Auth.AuthenticationResponseDto;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Service.GoogleAccountService;
import MbemX2.example.JobForMe.enums.AccountStatus;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * After Google has authenticated the user, sends the browser back to the Angular app at
 * {@code <FRONTEND_URL>/auth/google/callback} with one of:
 * <ul>
 *   <li>{@code code=…}: a one-time code the app exchanges for the normal JobForMe JWT;</li>
 *   <li>for a new Google user, a CUSTOMER account is created at once (no SMS step) and a
 *       {@code code=…} is returned as above;</li>
 *   <li>{@code status=link_required}: an existing, unlinked account uses the same email; its owner
 *       must enter its password before Google is linked (never linked on email alone);</li>
 *   <li>{@code error=unverified|suspended}.</li>
 * </ul>
 * Roles are the account's own roles; Google never grants ADMIN.
 */
@Slf4j
@Component
public class OAuth2AuthenticationSuccessHandler
        implements AuthenticationSuccessHandler {

    private static final String GOOGLE_SUBJECT = "PENDING_GOOGLE_SUBJECT";
    private static final String GOOGLE_EMAIL = "PENDING_GOOGLE_EMAIL";
    private static final String GOOGLE_NAME = "PENDING_GOOGLE_NAME";
    private static final String GOOGLE_PHOTO = "PENDING_GOOGLE_PHOTO";
    /** Id of the existing account proposed for linking (status=link_required). */
    public static final String GOOGLE_LINK_USER_ID = "PENDING_GOOGLE_LINK_USER_ID";
    public static final String GOOGLE_LINK_ATTEMPTS = "PENDING_GOOGLE_LINK_ATTEMPTS";
    /** A pending Google sign-up or link expires after 15 minutes of inactivity. */
    static final int PENDING_SESSION_SECONDS = 15 * 60;

    static final String CALLBACK_PATH = "/auth/google/callback";

    private final GoogleAccountService googleAccountService;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final GoogleLoginCodeStore codeStore;
    private final String frontendUrl;

    public OAuth2AuthenticationSuccessHandler(
            GoogleAccountService googleAccountService,
            JwtService jwtService,
            JwtProperties jwtProperties,
            GoogleLoginCodeStore codeStore,
            @Value("${app.frontend-url:http://localhost:4200}") String frontendUrl) {

        this.googleAccountService = googleAccountService;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
        this.codeStore = codeStore;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    /** The app page that receives the result of a Google sign-in. */
    static String callbackUrl(String frontendUrl, String query) {
        return frontendUrl.replaceAll("/+$", "") + CALLBACK_PATH + "?" + query;
    }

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

        response.setHeader("Cache-Control", "no-store");

        // Validate Google's identity information.
        if (googleSubject == null || googleSubject.isBlank()
                || email == null || email.isBlank()
                || !Boolean.TRUE.equals(emailVerified)) {

            endSession(request);
            response.sendRedirect(callbackUrl(frontendUrl, "error=unverified"));
            return;
        }

        // Only an already-linked Google identity signs in directly; a matching email is not proof.
        GoogleAccountService.Resolution resolution = googleAccountService.resolve(googleSubject, email);

        if (resolution.outcome() == GoogleAccountService.Outcome.LINK_REQUIRED) {
            // An unlinked account uses this email: its owner must confirm with its password once.
            HttpSession session = keepOnlyPendingGoogleIdentity(request);

            session.setAttribute(GOOGLE_SUBJECT, googleSubject);
            session.setAttribute(GOOGLE_EMAIL, email);
            session.setAttribute(GOOGLE_NAME, fullName);
            session.setAttribute(GOOGLE_PHOTO, profilePhoto);
            session.setAttribute(GOOGLE_LINK_USER_ID, resolution.user().getId());
            session.setAttribute(GOOGLE_LINK_ATTEMPTS, 0);

            response.sendRedirect(callbackUrl(frontendUrl, "status=link_required"));
            return;
        }

        User user;
        if (resolution.outcome() == GoogleAccountService.Outcome.NEW_USER) {
            // A new Google user: Google has verified the identity and the email, so the account is
            // created now as a plain CUSTOMER, without an SMS step and without a phone number.
            try {
                user = googleAccountService.createGoogleAccount(googleSubject, email, fullName, profilePhoto);
                log.info("Google sign-in: new CUSTOMER account #{} created.", user.getId());
            } catch (RuntimeException alreadyTaken) {
                // E.g. created at the same moment by a parallel sign-in: never overwrite, ask to retry.
                log.warn("Google sign-in: the account could not be created ({}).", alreadyTaken.getClass().getSimpleName());
                endSession(request);
                response.sendRedirect(callbackUrl(frontendUrl, "error=failed"));
                return;
            }
        } else {
            user = resolution.user();
        }

        // Do not authenticate suspended accounts.
        if (user.getAccountStatus() != AccountStatus.ACTIVE) {

            endSession(request);
            response.sendRedirect(callbackUrl(frontendUrl, "error=suspended"));
            return;
        }

        // Generate JobForMe's own JWT with the account's actual roles.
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

        // The temporary OAuth2 session is no longer needed: the app uses the JWT.
        endSession(request);

        response.sendRedirect(callbackUrl(frontendUrl, "code=" + codeStore.issue(authResponse)));
    }

    /**
     * Spring Security has just stored the Google login in the HTTP session. That session must not
     * act as a login for the API (only the JobForMe JWT does), so the stored security context is
     * removed and only the pending Google details are kept until the user finishes.
     */
    private static HttpSession keepOnlyPendingGoogleIdentity(HttpServletRequest request) {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(true);
        session.removeAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
        session.setMaxInactiveInterval(PENDING_SESSION_SECONDS);
        return session;
    }

    private static void endSession(HttpServletRequest request) {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }
}
