package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Config.AdminBootstrapProperties;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Service.AdminBootstrapService.Outcome;
import MbemX2.example.JobForMe.enums.RoleName;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;

    private AdminBootstrapService service(String email, String password, String phone, String name) {
        return new AdminBootstrapService(
                new AdminBootstrapProperties(email, password, phone, name), userRepository, passwordEncoder);
    }

    @Test
    void doesNothingWhenNoEmailIsConfigured() {
        assertEquals(Outcome.NOT_CONFIGURED, service("", null, null, null).bootstrap());
        assertEquals(Outcome.NOT_CONFIGURED, service(null, null, null, null).bootstrap());
        verifyNoInteractions(userRepository, passwordEncoder);
    }

    @Test
    void promotesAnExistingAccountOnlyWhenItsVerifiedPhoneAlsoMatches() {
        User user = User.createCustomer("Jane", "+237690000001", "jane@example.com");
        user.updatePasswordHash("existing-hash");
        when(userRepository.findByEmailIgnoreCase("jane@example.com")).thenReturn(Optional.of(user));

        assertEquals(Outcome.PROMOTED, service(" jane@example.com ", "ignored-pass", "+237 690 000 001", null).bootstrap());

        assertTrue(user.getRoles().contains(RoleName.ADMIN));
        assertTrue(user.getRoles().contains(RoleName.CUSTOMER));
        assertEquals("existing-hash", user.getPasswordHash());
        verify(userRepository).save(user);
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void neverPromotesAnAccountThatOnlySharesTheEmail() {
        // Someone registered first with the administrator's (unverified) email and their own phone.
        User squatter = User.createCustomer("Squatter", "+237699999999", "admin@example.com");
        when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.of(squatter));

        assertEquals(Outcome.INVALID_SETTINGS,
                service("admin@example.com", "S3cure-pass", "+237690000009", null).bootstrap());
        assertEquals(Outcome.INVALID_SETTINGS,
                service("admin@example.com", "S3cure-pass", null, null).bootstrap());

        assertFalse(squatter.getRoles().contains(RoleName.ADMIN));
        verify(userRepository, never()).save(any());
    }

    @Test
    void neverPromotesASuspendedAccount() {
        User suspended = User.createCustomer("Jane", "+237690000001", "jane@example.com");
        suspended.suspendAccount();
        when(userRepository.findByEmailIgnoreCase("jane@example.com")).thenReturn(Optional.of(suspended));

        assertEquals(Outcome.INVALID_SETTINGS,
                service("jane@example.com", null, "+237690000001", null).bootstrap());
        assertFalse(suspended.getRoles().contains(RoleName.ADMIN));
        verify(userRepository, never()).save(any());
    }

    @Test
    void anExistingAdministratorIsLeftUnchanged() {
        User user = User.createCustomer("Jane", "+237690000001", "jane@example.com");
        user.grantAdministratorRole();
        when(userRepository.findByEmailIgnoreCase("jane@example.com")).thenReturn(Optional.of(user));

        assertEquals(Outcome.ALREADY_ADMIN, service("jane@example.com", null, null, null).bootstrap());
        verify(userRepository, never()).save(any());
    }

    @Test
    void createsTheAdministratorWhenNoAccountExists() {
        when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.empty());
        when(userRepository.existsByPhoneNumber("+237690000009")).thenReturn(false);
        when(passwordEncoder.encode("S3cure-pass")).thenReturn("hashed");

        assertEquals(Outcome.CREATED,
                service("admin@example.com", "S3cure-pass", "+237 690 000 009", null).bootstrap());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertEquals("admin@example.com", saved.getValue().getEmail());
        assertEquals("+237690000009", saved.getValue().getPhoneNumber());
        assertEquals("Administrator", saved.getValue().getFullName());
        assertEquals("hashed", saved.getValue().getPasswordHash());
        assertTrue(saved.getValue().getRoles().contains(RoleName.ADMIN));
    }

    @Test
    void refusesToCreateWithoutAValidPasswordOrPhone() {
        when(userRepository.findByEmailIgnoreCase(any())).thenReturn(Optional.empty());

        assertEquals(Outcome.INVALID_SETTINGS, service("a@example.com", null, "+237690000009", null).bootstrap());
        assertEquals(Outcome.INVALID_SETTINGS, service("a@example.com", "short", "+237690000009", null).bootstrap());
        assertEquals(Outcome.INVALID_SETTINGS, service("a@example.com", "S3cure-pass", null, null).bootstrap());
        assertEquals(Outcome.INVALID_SETTINGS, service("a@example.com", "S3cure-pass", "690000009", null).bootstrap());
        verify(userRepository, never()).save(any());
    }

    @Test
    void refusesAPhoneNumberAlreadyUsedByAnotherAccount() {
        when(userRepository.findByEmailIgnoreCase(any())).thenReturn(Optional.empty());
        when(userRepository.existsByPhoneNumber("+237690000009")).thenReturn(true);

        assertEquals(Outcome.INVALID_SETTINGS,
                service("a@example.com", "S3cure-pass", "+237690000009", null).bootstrap());
        verify(userRepository, never()).save(any());
    }

    @Test
    void refusesAnInvalidEmail() {
        assertEquals(Outcome.INVALID_SETTINGS, service("not-an-email", "S3cure-pass", "+237690000009", null).bootstrap());
        verifyNoInteractions(userRepository);
    }
}
