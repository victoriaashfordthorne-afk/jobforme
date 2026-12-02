package MbemX2.example.JobForMe.Service;




import MbemX2.example.JobForMe.Dto.User.UserSuspensionRequestDto;
import MbemX2.example.JobForMe.Dto.User.UserSuspensionResponseDto;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Entity.UserSuspension;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Repository.UserSuspensionRepository;
import MbemX2.example.JobForMe.enums.AccountStatus;
import MbemX2.example.JobForMe.enums.RoleName;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserSuspensionServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserSuspensionRepository userSuspensionRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private UserSuspensionService userSuspensionService;

    private User admin;
    private User customer;
    private UserSuspensionRequestDto request;

    private final Long ADMIN_ID = 1L;
    private final Long USER_ID = 2L;
    private final Long SUSPENSION_ID = 10L;

    @BeforeEach
    void setUp() {
        admin = User.createCustomer(
                "Administrator",
                "+237600000001",
                "admin@example.com"
        );
        admin.getRoles().add(RoleName.ADMIN);

        customer = User.createCustomer(
                "John Customer",
                "+237600000002",
                "john@example.com"
        );

        request = new UserSuspensionRequestDto(
                "Violation of platform rules",
                LocalDateTime.now().plusDays(7)
        );
    }

    // --------------------------------------------------
    // SUSPEND USER
    // --------------------------------------------------

    @Test
    void suspendUserShouldSucceed() {

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(customer));

        when(userSuspensionRepository.save(any(UserSuspension.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        UserSuspensionResponseDto response =
                userSuspensionService.suspendUser(
                        ADMIN_ID,
                        USER_ID,
                        request
                );

        assertNotNull(response);
        assertEquals("John Customer", response.user().fullName());
        assertEquals("Administrator", response.admin().fullName());
        assertEquals("Violation of platform rules", response.reason());
        assertTrue(customer.getAccountStatus() == AccountStatus.SUSPENDED);

        verify(userRepository).save(customer);
        verify(userSuspensionRepository).save(any(UserSuspension.class));
    }

    @Test
    void suspendUserShouldFailWhenAdminDoesNotExist() {

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> userSuspensionService.suspendUser(
                        ADMIN_ID,
                        USER_ID,
                        request
                )
        );

        verifyNoInteractions(userSuspensionRepository);
    }

    @Test
    void suspendUserShouldFailWhenUserDoesNotExist() {

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> userSuspensionService.suspendUser(
                        ADMIN_ID,
                        USER_ID,
                        request
                )
        );

        verifyNoInteractions(userSuspensionRepository);
    }

    @Test
    void suspendUserShouldFailWhenRequesterIsNotAdministrator() {

        User normalUser = User.createCustomer(
                "Normal User",
                "+237600000003",
                "normal@example.com"
        );

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(normalUser));

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(customer));

        assertThrows(
                SecurityException.class,
                () -> userSuspensionService.suspendUser(
                        ADMIN_ID,
                        USER_ID,
                        request
                )
        );

        verify(userRepository, never()).save(any());
        verifyNoInteractions(userSuspensionRepository);
    }

    @Test
    void suspendUserShouldFailWhenTargetIsAdministrator() {

        User anotherAdmin = User.createCustomer(
                "Another Admin",
                "+237600000004",
                "anotheradmin@example.com"
        );
        anotherAdmin.getRoles().add(RoleName.ADMIN);

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(anotherAdmin));

        assertThrows(
                IllegalStateException.class,
                () -> userSuspensionService.suspendUser(
                        ADMIN_ID,
                        USER_ID,
                        request
                )
        );

        verify(userRepository, never()).save(any());
        verifyNoInteractions(userSuspensionRepository);
    }

    @Test
    void suspendUserShouldFailWhenUserIsAlreadySuspended() {

        customer.suspendAccount();

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(customer));

        assertThrows(
                IllegalStateException.class,
                () -> userSuspensionService.suspendUser(
                        ADMIN_ID,
                        USER_ID,
                        request
                )
        );

        verify(userRepository, never()).save(any());
        verifyNoInteractions(userSuspensionRepository);
    }

    @Test
    void suspendUserShouldFailWhenReasonIsBlank() {

        UserSuspensionRequestDto invalidRequest =
                new UserSuspensionRequestDto(
                        "   ",
                        LocalDateTime.now().plusDays(7)
                );

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(customer));

        assertThrows(
                IllegalArgumentException.class,
                () -> userSuspensionService.suspendUser(
                        ADMIN_ID,
                        USER_ID,
                        invalidRequest
                )
        );

        verify(userRepository, never()).save(any());
        verifyNoInteractions(userSuspensionRepository);
    }

    // --------------------------------------------------
    // REACTIVATE USER
    // --------------------------------------------------

    @Test
    void reactivateUserShouldSucceed() {

        customer.suspendAccount();

        UserSuspension suspension = UserSuspension.create(
                customer,
                admin,
                "Violation of platform rules",
                LocalDateTime.now().plusDays(7)
        );

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(customer));

        when(userSuspensionRepository
                .findTopByUserAndActiveTrueOrderBySuspendedAtDesc(customer))
                .thenReturn(Optional.of(suspension));

        when(userSuspensionRepository.save(suspension))
                .thenReturn(suspension);

        UserSuspensionResponseDto response =
                userSuspensionService.reactivateUser(
                        ADMIN_ID,
                        USER_ID
                );

        assertNotNull(response);
        assertFalse(response.active());
        assertEquals(AccountStatus.ACTIVE, customer.getAccountStatus());

        verify(userRepository).save(customer);
        verify(userSuspensionRepository).save(suspension);
    }

    @Test
    void reactivateUserShouldFailWhenNoActiveSuspensionExists() {

        customer.suspendAccount();

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(customer));

        when(userSuspensionRepository
                .findTopByUserAndActiveTrueOrderBySuspendedAtDesc(customer))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalStateException.class,
                () -> userSuspensionService.reactivateUser(
                        ADMIN_ID,
                        USER_ID
                )
        );

        verify(userRepository, never()).save(any());
    }

    @Test
    void reactivateUserShouldFailWhenRequesterIsNotAdministrator() {

        User normalUser = User.createCustomer(
                "Normal User",
                "+237600000003",
                "normal@example.com"
        );

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(normalUser));

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(customer));

        assertThrows(
                SecurityException.class,
                () -> userSuspensionService.reactivateUser(
                        ADMIN_ID,
                        USER_ID
                )
        );

        verifyNoInteractions(userSuspensionRepository);
    }

    // --------------------------------------------------
    // GET SUSPENSION BY ID
    // --------------------------------------------------

    @Test
    void getSuspensionByIdShouldSucceed() {

        UserSuspension suspension = UserSuspension.create(
                customer,
                admin,
                "Violation of platform rules",
                LocalDateTime.now().plusDays(7)
        );

        when(userSuspensionRepository.findById(SUSPENSION_ID))
                .thenReturn(Optional.of(suspension));

        UserSuspensionResponseDto response =
                userSuspensionService.getSuspensionById(SUSPENSION_ID);

        assertNotNull(response);
        assertEquals("Violation of platform rules", response.reason());
    }

    @Test
    void getSuspensionByIdShouldFailWhenRecordDoesNotExist() {

        when(userSuspensionRepository.findById(SUSPENSION_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> userSuspensionService.getSuspensionById(SUSPENSION_ID)
        );
    }

    // --------------------------------------------------
    // GET SUSPENSIONS BY USER
    // --------------------------------------------------

    @Test
    void getSuspensionsByUserShouldSucceed() {

        UserSuspension suspension = UserSuspension.create(
                customer,
                admin,
                "Violation of platform rules",
                LocalDateTime.now().plusDays(7)
        );

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(customer));

        when(userSuspensionRepository
                .findByUserOrderBySuspendedAtDesc(customer))
                .thenReturn(List.of(suspension));

        List<UserSuspensionResponseDto> responses =
                userSuspensionService.getSuspensionsByUser(USER_ID);

        assertEquals(1, responses.size());
        assertEquals(
                "Violation of platform rules",
                responses.get(0).reason()
        );
    }

    @Test
    void getSuspensionsByUserShouldReturnEmptyList() {

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(customer));

        when(userSuspensionRepository
                .findByUserOrderBySuspendedAtDesc(customer))
                .thenReturn(List.of());

        List<UserSuspensionResponseDto> responses =
                userSuspensionService.getSuspensionsByUser(USER_ID);

        assertTrue(responses.isEmpty());
    }

    @Test
    void getSuspensionsByUserShouldFailWhenUserDoesNotExist() {

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> userSuspensionService.getSuspensionsByUser(USER_ID)
        );
    }

    // --------------------------------------------------
    // GET ACTIVE SUSPENSIONS
    // --------------------------------------------------

    @Test
    void getActiveSuspensionsShouldSucceed() {

        UserSuspension suspension = UserSuspension.create(
                customer,
                admin,
                "Violation of platform rules",
                LocalDateTime.now().plusDays(7)
        );

        when(userSuspensionRepository.findByActiveTrue())
                .thenReturn(List.of(suspension));

        List<UserSuspensionResponseDto> responses =
                userSuspensionService.getActiveSuspensions();

        assertEquals(1, responses.size());
        assertTrue(responses.get(0).active());
    }

    @Test
    void getActiveSuspensionsShouldReturnEmptyList() {

        when(userSuspensionRepository.findByActiveTrue())
                .thenReturn(List.of());

        List<UserSuspensionResponseDto> responses =
                userSuspensionService.getActiveSuspensions();

        assertTrue(responses.isEmpty());
    }
}

