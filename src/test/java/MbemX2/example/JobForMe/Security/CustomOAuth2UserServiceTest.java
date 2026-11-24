
package MbemX2.example.JobForMe.Security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class CustomOAuth2UserServiceTest {

    private static final String USER_INFO_URI =
            "https://google.example.com/userinfo";

    private CustomOAuth2UserService service;
    private MockRestServiceServer mockServer;

    @BeforeEach
    void setUp() {
        RestTemplate restTemplate = new RestTemplate();

        mockServer = MockRestServiceServer.bindTo(restTemplate).build();

        service = new CustomOAuth2UserService();
        service.setRestOperations(restTemplate);
    }

    private OAuth2UserRequest createUserRequest(String registrationId) {
        ClientRegistration registration =
                ClientRegistration.withRegistrationId(registrationId)
                        .clientId("test-client")
                        .clientSecret("test-secret")
                        .clientAuthenticationMethod(
                                ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                        .authorizationGrantType(
                                AuthorizationGrantType.AUTHORIZATION_CODE)
                        .redirectUri(
                                "{baseUrl}/login/oauth2/code/{registrationId}")
                        .scope("openid", "email", "profile")
                        .authorizationUri(
                                "https://example.com/oauth/authorize")
                        .tokenUri("https://example.com/oauth/token")
                        .userInfoUri(USER_INFO_URI)
                        .userNameAttributeName("sub")
                        .clientName("Google")
                        .build();

        OAuth2AccessToken accessToken = new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER,
                "test-access-token",
                Instant.now(),
                Instant.now().plusSeconds(300),
                Set.of("openid", "email", "profile")
        );

        return new OAuth2UserRequest(registration, accessToken);
    }

    private void mockGoogleUserInfo(String json) {
        mockServer.expect(requestTo(USER_INFO_URI))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    }

    @Test
    void shouldReturnGoogleUserWhenAccountIsValidAndEmailIsVerified() {
        mockGoogleUserInfo("""
                {
                    "sub": "google-user-123",
                    "email": "user@example.com",
                    "email_verified": true,
                    "name": "Test User"
                }
                """);

        OAuth2User result =
                service.loadUser(createUserRequest("google"));

        assertNotNull(result);
        assertEquals("google-user-123", result.getAttribute("sub"));
        assertEquals("user@example.com", result.getAttribute("email"));
        assertEquals(Boolean.TRUE, result.getAttribute("email_verified"));

        mockServer.verify();
    }

    @Test
    void shouldRejectUnsupportedOAuth2Provider() {
        OAuth2AuthenticationException exception = assertThrows(
                OAuth2AuthenticationException.class,
                () -> service.loadUser(createUserRequest("facebook"))
        );

        assertEquals(
                "invalid_google_account",
                exception.getError().getErrorCode()
        );
    }

    @Test
    void shouldRejectGoogleAccountWithoutSubject() {
        mockGoogleUserInfo("""
                {
                    "email": "user@example.com",
                    "email_verified": true
                }
                """);

        OAuth2AuthenticationException exception = assertThrows(
                OAuth2AuthenticationException.class,
                () -> service.loadUser(createUserRequest("google"))
        );

        assertEquals(
                "invalid_google_account",
                exception.getError().getErrorCode()
        );

        mockServer.verify();
    }

    @Test
    void shouldRejectGoogleAccountWithoutEmail() {
        mockGoogleUserInfo("""
                {
                    "sub": "google-user-123",
                    "email_verified": true
                }
                """);

        OAuth2AuthenticationException exception = assertThrows(
                OAuth2AuthenticationException.class,
                () -> service.loadUser(createUserRequest("google"))
        );

        assertEquals(
                "invalid_google_account",
                exception.getError().getErrorCode()
        );

        mockServer.verify();
    }

    @Test
    void shouldRejectGoogleAccountWithUnverifiedEmail() {
        mockGoogleUserInfo("""
                {
                    "sub": "google-user-123",
                    "email": "user@example.com",
                    "email_verified": false
                }
                """);

        OAuth2AuthenticationException exception = assertThrows(
                OAuth2AuthenticationException.class,
                () -> service.loadUser(createUserRequest("google"))
        );

        assertEquals(
                "invalid_google_account",
                exception.getError().getErrorCode()
        );

        mockServer.verify();
    }
}
