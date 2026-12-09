
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Service.GoogleAccountService.Outcome;
import MbemX2.example.JobForMe.exception.OperationForbiddenException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** Google identities are never linked to an existing account on email alone. */
@ExtendWith(MockitoExtension.class)
class GoogleAccountServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private GoogleAccountService googleAccountService;

    private static final String GOOGLE_SUBJECT = "google-subject-123";
    private static final String EMAIL = "user@example.com";

    @BeforeEach
    void setUp() {
        googleAccountService = new GoogleAccountService(userRepository, passwordEncoder);
    }

    private static User account(String email) {
        User user = User.createCustomer("John Mbarga", "+237690123456", email);
        ReflectionTestUtils.setField(user, "id", 11L);
        user.updatePasswordHash("hash");
        return user;
    }

    // INPUT VALIDATION

    @Test
    void resolve_shouldRejectMissingGoogleSubjectOrEmail() {
        assertThrows(IllegalArgumentException.class, () -> googleAccountService.resolve(null, EMAIL));
        assertThrows(IllegalArgumentException.class, () -> googleAccountService.resolve("   ", EMAIL));
        assertThrows(IllegalArgumentException.class, () -> googleAccountService.resolve(GOOGLE_SUBJECT, null));
        assertThrows(IllegalArgumentException.class, () -> googleAccountService.resolve(GOOGLE_SUBJECT, "   "));
        verifyNoInteractions(userRepository);
    }

    // RESOLUTION (read-only)

    @Test
    void resolve_shouldSignInAnAlreadyLinkedGoogleAccount() {
        User existingUser = account(EMAIL);
        when(userRepository.findByGoogleSubject(GOOGLE_SUBJECT)).thenReturn(Optional.of(existingUser));

        GoogleAccountService.Resolution result = googleAccountService.resolve(GOOGLE_SUBJECT, EMAIL);

        assertEquals(Outcome.LINKED_ACCOUNT, result.outcome());
        assertSame(existingUser, result.user());
        verify(userRepository, never()).findByEmailIgnoreCase(anyString());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void resolve_shouldNeverLinkAnExistingAccountOnEmailAlone() {
        User existingUser = account(EMAIL);
        when(userRepository.findByGoogleSubject(GOOGLE_SUBJECT)).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(existingUser));

        GoogleAccountService.Resolution result = googleAccountService.resolve(GOOGLE_SUBJECT, EMAIL);

        assertEquals(Outcome.LINK_REQUIRED, result.outcome());
        assertNull(existingUser.getGoogleSubject(), "the account must not be linked yet");
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void resolve_shouldTreatAnUnknownEmailAsANewUser() {
        when(userRepository.findByGoogleSubject(GOOGLE_SUBJECT)).thenReturn(Optional.empty());
        when(userRepository.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.empty());

        GoogleAccountService.Resolution result = googleAccountService.resolve(GOOGLE_SUBJECT, EMAIL);

        assertEquals(Outcome.NEW_USER, result.outcome());
        assertNull(result.user());
        verify(userRepository, never()).save(any(User.class));
    }

    // NEW GOOGLE ACCOUNTS (no SMS step)

    @Test
    void create_shouldMakeACustomerWithoutPhoneOrPasswordLinkedToGoogle() {
        when(userRepository.findByGoogleSubject(GOOGLE_SUBJECT)).thenReturn(Optional.empty());
        when(userRepository.existsByEmailIgnoreCase(EMAIL)).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User created = googleAccountService.createGoogleAccount(GOOGLE_SUBJECT, EMAIL, "Ama N.", "https://photo");

        assertEquals(java.util.Set.of(MbemX2.example.JobForMe.enums.RoleName.CUSTOMER), created.getRoles(),
                "Google never grants ADMIN or SERVICE_PROVIDER");
        assertEquals(GOOGLE_SUBJECT, created.getGoogleSubject());
        assertEquals(EMAIL, created.getEmail());
        assertNull(created.getPhoneNumber());
        assertFalse(created.hasPassword());
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void create_shouldNeverTakeOverOrDuplicateAnExistingAccount() {
        when(userRepository.findByGoogleSubject(GOOGLE_SUBJECT)).thenReturn(Optional.of(account(EMAIL)));
        assertThrows(IllegalStateException.class,
                () -> googleAccountService.createGoogleAccount(GOOGLE_SUBJECT, EMAIL, "Ama", null));

        when(userRepository.findByGoogleSubject("other-subject")).thenReturn(Optional.empty());
        when(userRepository.existsByEmailIgnoreCase(EMAIL)).thenReturn(true);
        assertThrows(IllegalStateException.class,
                () -> googleAccountService.createGoogleAccount("other-subject", EMAIL, "Ama", null));

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void create_shouldRefuseMissingGoogleIdentityOrEmail() {
        assertThrows(IllegalArgumentException.class, () -> googleAccountService.createGoogleAccount(null, EMAIL, "A", null));
        assertThrows(IllegalArgumentException.class, () -> googleAccountService.createGoogleAccount(GOOGLE_SUBJECT, " ", "A", null));
        verifyNoInteractions(userRepository);
    }

    // LINKING AFTER PROOF OF OWNERSHIP

    @Test
    void link_shouldLinkOnlyWithTheAccountsCorrectPassword() {
        User existingUser = account(EMAIL);
        when(userRepository.findById(11L)).thenReturn(Optional.of(existingUser));
        when(passwordEncoder.matches("right", "hash")).thenReturn(true);
        when(userRepository.save(existingUser)).thenReturn(existingUser);

        googleAccountService.linkAfterPasswordCheck(11L, GOOGLE_SUBJECT, "USER@example.com", "right");

        assertEquals(GOOGLE_SUBJECT, existingUser.getGoogleSubject());
        verify(userRepository).save(existingUser);
    }

    @Test
    void link_shouldRefuseAWrongPasswordWithoutLinking() {
        User existingUser = account(EMAIL);
        when(userRepository.findById(11L)).thenReturn(Optional.of(existingUser));
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> googleAccountService.linkAfterPasswordCheck(11L, GOOGLE_SUBJECT, EMAIL, "wrong"));

        assertEquals("Incorrect password.", error.getMessage());
        assertNull(existingUser.getGoogleSubject());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void link_shouldRefuseAnAccountWhoseEmailChangedMeanwhile() {
        User existingUser = account("other@example.com");
        when(userRepository.findById(11L)).thenReturn(Optional.of(existingUser));

        assertThrows(IllegalStateException.class,
                () -> googleAccountService.linkAfterPasswordCheck(11L, GOOGLE_SUBJECT, EMAIL, "right"));
        verifyNoInteractions(passwordEncoder);
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void link_shouldRefuseAnAccountAlreadyLinkedToAnotherGoogleIdentity() {
        User existingUser = account(EMAIL);
        existingUser.linkGoogleAccount("another-google-subject");
        when(userRepository.findById(11L)).thenReturn(Optional.of(existingUser));

        assertThrows(IllegalStateException.class,
                () -> googleAccountService.linkAfterPasswordCheck(11L, GOOGLE_SUBJECT, EMAIL, "right"));

        assertEquals("another-google-subject", existingUser.getGoogleSubject());
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void link_shouldRefuseSuspendedAccountsAndAccountsWithoutPassword() {
        User suspended = account(EMAIL);
        suspended.suspendAccount();
        when(userRepository.findById(11L)).thenReturn(Optional.of(suspended));
        assertThrows(OperationForbiddenException.class,
                () -> googleAccountService.linkAfterPasswordCheck(11L, GOOGLE_SUBJECT, EMAIL, "right"));

        User noPassword = User.createCustomer("No Password", "+237690123457", EMAIL);
        when(userRepository.findById(12L)).thenReturn(Optional.of(noPassword));
        assertThrows(IllegalStateException.class,
                () -> googleAccountService.linkAfterPasswordCheck(12L, GOOGLE_SUBJECT, EMAIL, "anything"));

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(passwordEncoder);
    }
}
