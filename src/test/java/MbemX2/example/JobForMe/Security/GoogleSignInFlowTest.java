package MbemX2.example.JobForMe.Security;

import MbemX2.example.JobForMe.Dto.Auth.AuthenticationResponseDto;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Service.GoogleAccountService;
import MbemX2.example.JobForMe.enums.RoleName;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

/** Google sign-in hand-over to the Angular app: redirects, one-time codes and roles. */
@ExtendWith(MockitoExtension.class)
class GoogleSignInFlowTest {

    private static final String FRONTEND = "https://app.example.com/";

    @Mock private GoogleAccountService googleAccountService;
    @Mock private JwtService jwtService;

    private GoogleLoginCodeStore codeStore;
    private OAuth2AuthenticationSuccessHandler successHandler;

    @BeforeEach
    void setUp() {
        codeStore = new GoogleLoginCodeStore();
        successHandler = new OAuth2AuthenticationSuccessHandler(googleAccountService, jwtService,
                new JwtProperties("x".repeat(44), 1_800_000L), codeStore, FRONTEND);
    }

    private TestingAuthenticationToken google(boolean emailVerified) {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("sub", "google-123");
        attributes.put("email", "ama@example.com");
        attributes.put("name", "Ama N.");
        attributes.put("email_verified", emailVerified);
        DefaultOAuth2User user = new DefaultOAuth2User(List.of(), attributes, "sub");
        return new TestingAuthenticationToken(user, null);
    }

    private static GoogleAccountService.Resolution linked(User user) {
        return new GoogleAccountService.Resolution(GoogleAccountService.Outcome.LINKED_ACCOUNT, user);
    }

    // (accounts below have id 7)
    private User account(RoleName... extraRoles) {
        User user = User.createCustomer("Ama N.", "+237690900001", "ama@example.com");
        ReflectionTestUtils.setField(user, "id", 7L);
        for (RoleName role : extraRoles) {
            user.getRoles().add(role);
        }
        return user;
    }

    @Test
    void anExistingAccountGetsAOneTimeCodeWithItsOwnRoles() throws Exception {
        when(googleAccountService.resolve("google-123", "ama@example.com"))
                .thenReturn(linked(account(RoleName.SERVICE_PROVIDER)));
        when(jwtService.generateToken(anyLong(), anyString(), anyCollection())).thenReturn("jwt-value");

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession(true);
        MockHttpServletResponse response = new MockHttpServletResponse();

        successHandler.onAuthenticationSuccess(request, response, google(true));

        String location = response.getRedirectedUrl();
        assertNotNull(location);
        assertTrue(location.startsWith("https://app.example.com/auth/google/callback?code="), location);
        assertFalse(location.contains("jwt-value"), "the JWT never goes in the URL");

        String code = location.substring(location.indexOf("code=") + 5);
        AuthenticationResponseDto result = codeStore.redeem(code).orElseThrow();
        assertEquals("jwt-value", result.accessToken());
        assertEquals(Set.of("CUSTOMER", "SERVICE_PROVIDER"), Set.copyOf(result.roles()));
        assertTrue(codeStore.redeem(code).isEmpty(), "a code works only once");
    }

    @Test
    void googleNeverGrantsAdministratorRights() throws Exception {
        when(googleAccountService.resolve(anyString(), anyString())).thenReturn(linked(account()));
        when(jwtService.generateToken(anyLong(), anyString(), anyCollection())).thenReturn("jwt");

        MockHttpServletResponse response = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(new MockHttpServletRequest(), response, google(true));

        String code = response.getRedirectedUrl().substring(response.getRedirectedUrl().indexOf("code=") + 5);
        assertEquals(Set.of("CUSTOMER"), Set.copyOf(codeStore.redeem(code).orElseThrow().roles()));
    }

    @Test
    void aNewGoogleUserIsSignedInAsACustomerWithoutAnySmsStep() throws Exception {
        when(googleAccountService.resolve(anyString(), anyString()))
                .thenReturn(new GoogleAccountService.Resolution(GoogleAccountService.Outcome.NEW_USER, null));
        User created = User.createFromGoogle("Ama N.", "ama@example.com", "google-123", null);
        ReflectionTestUtils.setField(created, "id", 8L);
        when(googleAccountService.createGoogleAccount("google-123", "ama@example.com", "Ama N.", null)).thenReturn(created);
        when(jwtService.generateToken(anyLong(), org.mockito.ArgumentMatchers.isNull(), anyCollection())).thenReturn("jwt-new");

        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(request, response, google(true));

        String location = response.getRedirectedUrl();
        assertTrue(location.startsWith("https://app.example.com/auth/google/callback?code="), location);
        assertFalse(location.contains("phone_required"));
        AuthenticationResponseDto result = codeStore.redeem(location.substring(location.indexOf("code=") + 5)).orElseThrow();
        assertEquals("jwt-new", result.accessToken());
        assertEquals(Set.of("CUSTOMER"), Set.copyOf(result.roles()), "a new Google user is never ADMIN or provider");
        assertNull(result.phoneNumber());
        assertNull(request.getSession(false), "no pending session is kept");
    }

    @Test
    void aFailedAccountCreationReturnsAnErrorAndSignsNobodyIn() throws Exception {
        when(googleAccountService.resolve(anyString(), anyString()))
                .thenReturn(new GoogleAccountService.Resolution(GoogleAccountService.Outcome.NEW_USER, null));
        when(googleAccountService.createGoogleAccount(anyString(), anyString(), any(), any()))
                .thenThrow(new IllegalStateException("An account already exists with this email address."));

        MockHttpServletResponse response = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(new MockHttpServletRequest(), response, google(true));

        assertEquals("https://app.example.com/auth/google/callback?error=failed", response.getRedirectedUrl());
        verifyNoInteractions(jwtService);
    }

    @Test
    void anExistingAdministratorKeepsTheAdminRoleWithGoogle() throws Exception {
        when(googleAccountService.resolve(anyString(), anyString())).thenReturn(linked(account(RoleName.ADMIN)));
        when(jwtService.generateToken(anyLong(), anyString(), anyCollection())).thenReturn("jwt-admin");

        MockHttpServletResponse response = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(new MockHttpServletRequest(), response, google(true));

        String code = response.getRedirectedUrl().substring(response.getRedirectedUrl().indexOf("code=") + 5);
        assertEquals(Set.of("CUSTOMER", "ADMIN"), Set.copyOf(codeStore.redeem(code).orElseThrow().roles()));
        verify(googleAccountService, never()).createGoogleAccount(any(), any(), any(), any());
    }

    @Test
    void anUnlinkedAccountWithTheSameEmailIsNeverSignedInOnEmailAlone() throws Exception {
        User sameEmail = account();
        when(googleAccountService.resolve(anyString(), anyString()))
                .thenReturn(new GoogleAccountService.Resolution(GoogleAccountService.Outcome.LINK_REQUIRED, sameEmail));

        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(request, response, google(true));

        assertEquals("https://app.example.com/auth/google/callback?status=link_required", response.getRedirectedUrl());
        assertEquals(7L, request.getSession(false).getAttribute(OAuth2AuthenticationSuccessHandler.GOOGLE_LINK_USER_ID));
        assertNull(sameEmail.getGoogleSubject(), "nothing is linked before the password check");
        verifyNoInteractions(jwtService);
    }

    @Test
    void thePendingGoogleSessionIsNotALoginForTheApi() throws Exception {
        when(googleAccountService.resolve(anyString(), anyString()))
                .thenReturn(new GoogleAccountService.Resolution(GoogleAccountService.Outcome.LINK_REQUIRED, account()));

        MockHttpServletRequest request = new MockHttpServletRequest();
        // What Spring Security stores before calling the success handler.
        request.getSession(true).setAttribute(
                org.springframework.security.web.context.HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                new Object());

        successHandler.onAuthenticationSuccess(request, new MockHttpServletResponse(), google(true));

        var session = request.getSession(false);
        assertNull(session.getAttribute(
                org.springframework.security.web.context.HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
        assertEquals(OAuth2AuthenticationSuccessHandler.PENDING_SESSION_SECONDS, session.getMaxInactiveInterval());
        assertNull(org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void anUnverifiedGoogleEmailIsRefused() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(new MockHttpServletRequest(), response, google(false));

        assertEquals("https://app.example.com/auth/google/callback?error=unverified", response.getRedirectedUrl());
        verifyNoInteractions(googleAccountService, jwtService);
    }

    @Test
    void aSuspendedAccountIsRefused() throws Exception {
        User suspended = account();
        suspended.suspendAccount();
        when(googleAccountService.resolve(anyString(), anyString())).thenReturn(linked(suspended));

        MockHttpServletResponse response = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(new MockHttpServletRequest(), response, google(true));

        assertEquals("https://app.example.com/auth/google/callback?error=suspended", response.getRedirectedUrl());
        verifyNoInteractions(jwtService);
    }

    @Test
    void cancellingOnGoogleAndOtherFailuresGoBackToTheApp() throws Exception {
        OAuth2AuthenticationFailureHandler failureHandler = new OAuth2AuthenticationFailureHandler(FRONTEND);

        MockHttpServletResponse cancelled = new MockHttpServletResponse();
        failureHandler.onAuthenticationFailure(new MockHttpServletRequest(), cancelled,
                new OAuth2AuthenticationException(new OAuth2Error("access_denied")));
        assertEquals("https://app.example.com/auth/google/callback?error=cancelled", cancelled.getRedirectedUrl());

        MockHttpServletResponse failed = new MockHttpServletResponse();
        failureHandler.onAuthenticationFailure(new MockHttpServletRequest(), failed,
                new OAuth2AuthenticationException(new OAuth2Error("invalid_token_response")));
        assertEquals("https://app.example.com/auth/google/callback?error=failed", failed.getRedirectedUrl());
    }

    @Test
    void codesExpireAfterSixtySeconds() {
        Instant start = Instant.parse("2026-12-02T10:00:00Z");
        GoogleLoginCodeStore early = new GoogleLoginCodeStore(Clock.fixed(start, ZoneOffset.UTC));
        String code = early.issue(new AuthenticationResponseDto("t", "Bearer", 1L, 1L, "A", "+2376", null, Set.of("CUSTOMER")));

        GoogleLoginCodeStore late = new GoogleLoginCodeStore(Clock.fixed(start.plusSeconds(61), ZoneOffset.UTC));
        ReflectionTestUtils.setField(late, "entries", ReflectionTestUtils.getField(early, "entries"));

        assertTrue(late.redeem(code).isEmpty());
        assertTrue(early.redeem("unknown").isEmpty());
        assertTrue(early.redeem(null).isEmpty());
    }
}
