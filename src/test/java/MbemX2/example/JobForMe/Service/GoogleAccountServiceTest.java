
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GoogleAccountServiceTest {

    @Mock
    private UserRepository userRepository;

    private GoogleAccountService googleAccountService;

    private static final String GOOGLE_SUBJECT = "google-subject-123";
    private static final String EMAIL = "user@example.com";

    @BeforeEach
    void setUp() {
        googleAccountService = new GoogleAccountService(userRepository);
    }

    // INPUT VALIDATION TESTS

    @Test
    void findOrLinkExistingAccount_shouldRejectNullGoogleSubject() {

        assertThrows(
                IllegalArgumentException.class,
                () -> googleAccountService.findOrLinkExistingAccount(
                        null,
                        EMAIL
                )
        );

        verifyNoInteractions(userRepository);
    }

    @Test
    void findOrLinkExistingAccount_shouldRejectBlankGoogleSubject() {

        assertThrows(
                IllegalArgumentException.class,
                () -> googleAccountService.findOrLinkExistingAccount(
                        "   ",
                        EMAIL
                )
        );

        verifyNoInteractions(userRepository);
    }

    @Test
    void findOrLinkExistingAccount_shouldRejectNullEmail() {

        assertThrows(
                IllegalArgumentException.class,
                () -> googleAccountService.findOrLinkExistingAccount(
                        GOOGLE_SUBJECT,
                        null
                )
        );

        verifyNoInteractions(userRepository);
    }

    @Test
    void findOrLinkExistingAccount_shouldRejectBlankEmail() {

        assertThrows(
                IllegalArgumentException.class,
                () -> googleAccountService.findOrLinkExistingAccount(
                        GOOGLE_SUBJECT,
                        "   "
                )
        );

        verifyNoInteractions(userRepository);
    }

    // EXISTING GOOGLE ACCOUNT TESTS

    @Test
    void findOrLinkExistingAccount_shouldReturnAlreadyLinkedGoogleAccount() {

        User existingUser = mock(User.class);

        when(userRepository.findByGoogleSubject(GOOGLE_SUBJECT))
                .thenReturn(Optional.of(existingUser));

        User result = googleAccountService.findOrLinkExistingAccount(
                GOOGLE_SUBJECT,
                EMAIL
        );

        assertNotNull(result);
        assertSame(existingUser, result);

        verify(userRepository).findByGoogleSubject(GOOGLE_SUBJECT);
        verify(userRepository, never()).findByEmailIgnoreCase(anyString());
        verify(userRepository, never()).save(any(User.class));
    }

    // EXISTING EMAIL ACCOUNT TESTS

    @Test
    void findOrLinkExistingAccount_shouldLinkGoogleToExistingEmailAccount() {

        User existingUser = mock(User.class);

        when(userRepository.findByGoogleSubject(GOOGLE_SUBJECT))
                .thenReturn(Optional.empty());

        when(userRepository.findByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(existingUser));

        when(userRepository.save(existingUser))
                .thenReturn(existingUser);

        User result = googleAccountService.findOrLinkExistingAccount(
                GOOGLE_SUBJECT,
                EMAIL
        );

        assertNotNull(result);
        assertSame(existingUser, result);

        verify(userRepository).findByGoogleSubject(GOOGLE_SUBJECT);
        verify(userRepository).findByEmailIgnoreCase(EMAIL);
        verify(existingUser).linkGoogleAccount(GOOGLE_SUBJECT);
        verify(userRepository).save(existingUser);
    }

    // NEW GOOGLE ACCOUNT TESTS

    @Test
    void findOrLinkExistingAccount_shouldReturnNullWhenNoExistingAccountExists() {

        when(userRepository.findByGoogleSubject(GOOGLE_SUBJECT))
                .thenReturn(Optional.empty());

        when(userRepository.findByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.empty());

        User result = googleAccountService.findOrLinkExistingAccount(
                GOOGLE_SUBJECT,
                EMAIL
        );

        assertNull(result);

        verify(userRepository).findByGoogleSubject(GOOGLE_SUBJECT);
        verify(userRepository).findByEmailIgnoreCase(EMAIL);
        verify(userRepository, never()).save(any(User.class));
    }

    // GOOGLE ACCOUNT LINKING SECURITY TESTS

    @Test
    void findOrLinkExistingAccount_shouldRejectDifferentGoogleIdentity() {

        User existingUser = User.createCustomer(
                "John Mbarga",
                "+237690123456",
                EMAIL
        );

        existingUser.linkGoogleAccount("another-google-subject");

        when(userRepository.findByGoogleSubject(GOOGLE_SUBJECT))
                .thenReturn(Optional.empty());

        when(userRepository.findByEmailIgnoreCase(EMAIL))
                .thenReturn(Optional.of(existingUser));

        assertThrows(
                IllegalStateException.class,
                () -> googleAccountService.findOrLinkExistingAccount(
                        GOOGLE_SUBJECT,
                        EMAIL
                )
        );

        assertEquals(
                "another-google-subject",
                existingUser.getGoogleSubject()
        );

        verify(userRepository, never()).save(any(User.class));
    }
}
