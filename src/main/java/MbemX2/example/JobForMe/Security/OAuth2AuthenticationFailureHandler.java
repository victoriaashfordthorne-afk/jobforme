
package MbemX2.example.JobForMe.Security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Sends the browser back to the Angular app when Google sign-in did not succeed:
 * {@code error=cancelled} when the user closed or refused the Google consent screen,
 * {@code error=failed} otherwise (the details are only logged).
 */
@Slf4j
@Component
public class OAuth2AuthenticationFailureHandler
        implements AuthenticationFailureHandler {

    private final String frontendUrl;

    public OAuth2AuthenticationFailureHandler(
            @Value("${app.frontend-url:http://localhost:4200}") String frontendUrl) {
        this.frontendUrl = frontendUrl;
    }

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception
    ) throws IOException, ServletException {

        SecurityContextHolder.clearContext();

        boolean cancelled = exception instanceof OAuth2AuthenticationException oauth2
                && "access_denied".equals(oauth2.getError().getErrorCode());

        if (!cancelled) {
            log.warn("Google sign-in failed: {}", exception.getMessage());
        }

        response.setHeader("Cache-Control", "no-store");
        response.sendRedirect(OAuth2AuthenticationSuccessHandler.callbackUrl(
                frontendUrl, cancelled ? "error=cancelled" : "error=failed"));
    }
}
