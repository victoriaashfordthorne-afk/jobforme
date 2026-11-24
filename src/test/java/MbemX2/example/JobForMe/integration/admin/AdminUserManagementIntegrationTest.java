
package MbemX2.example.JobForMe.integration.admin;

import MbemX2.example.JobForMe.Dto.User.UserSuspensionRequestDto;
import MbemX2.example.JobForMe.Dto.User.UserSuspensionResponseDto;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Entity.UserSuspension;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Repository.UserSuspensionRepository;
import MbemX2.example.JobForMe.Service.AdminService;
import MbemX2.example.JobForMe.enums.AccountStatus;
import MbemX2.example.JobForMe.enums.RoleName;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AdminUserManagementIntegrationTest {

    @Autowired
    private AdminService adminService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserSuspensionRepository userSuspensionRepository;

    @Autowired
    private EntityManager entityManager;

    private User admin;
    private User user;

    @BeforeEach
    void setUp() {

        admin = User.createCustomer(
                "Test Administrator",
                "+237690000001",
                "admin@test.com"
        );

        admin.getRoles().add(RoleName.ADMIN);
        admin = userRepository.save(admin);

        user = User.createCustomer(
                "Test User",
                "+237690000002",
                "user@test.com"
        );

        user = userRepository.save(user);

        entityManager.flush();
        entityManager.clear();

        admin = userRepository.findById(admin.getId()).orElseThrow();
        user = userRepository.findById(user.getId()).orElseThrow();
    }

    // =========================================================
    // USER MANAGEMENT
    // =========================================================

    @Test
    void getAllUsers_ShouldReturnAllUsers_WhenAdministratorIsValid() {

        List<?> users = adminService.getAllUsers(admin.getId());

        assertNotNull(users);
        assertEquals(2, users.size());
    }

    @Test
    void getAllUsers_ShouldRejectNonAdministrator() {

        assertThrows(
                SecurityException.class,
                () -> adminService.getAllUsers(user.getId())
        );
    }

    @Test
    void getAllUsers_ShouldRejectUnknownAdministrator() {

        assertThrows(
                IllegalArgumentException.class,
                () -> adminService.getAllUsers(999999L)
        );
    }

    @Test
    void getUserDetails_ShouldReturnUserDetails_WhenAdministratorIsValid() {

        Object result = adminService.getUserDetails(
                admin.getId(),
                user.getId()
        );

        assertNotNull(result);
    }

    @Test
    void getUserDetails_ShouldRejectNonAdministrator() {

        assertThrows(
                SecurityException.class,
                () -> adminService.getUserDetails(
                        user.getId(),
                        admin.getId()
                )
        );
    }

    @Test
    void getUserDetails_ShouldRejectUnknownUser() {

        assertThrows(
                IllegalArgumentException.class,
                () -> adminService.getUserDetails(
                        admin.getId(),
                        999999L
                )
        );
    }

    // =========================================================
    // USER SUSPENSION
    // =========================================================

    @Test
    void suspendUser_ShouldSuspendAccountIndefinitely() {

        UserSuspensionRequestDto request =
                new UserSuspensionRequestDto(
                        "Repeated violation of platform rules.",
                        null
                );

        UserSuspensionResponseDto response =
                adminService.suspendUser(
                        admin.getId(),
                        user.getId(),
                        request
                );

        assertNotNull(response);
        assertNotNull(response.id());
        assertEquals(
                "Repeated violation of platform rules.",
                response.reason()
        );
        assertTrue(response.active());
        assertNull(response.suspensionEndsAt());
        assertNotNull(response.suspendedAt());

        entityManager.flush();
        entityManager.clear();

        User persistedUser = userRepository
                .findById(user.getId())
                .orElseThrow();

        assertEquals(
                AccountStatus.SUSPENDED,
                persistedUser.getAccountStatus()
        );

        UserSuspension persistedSuspension =
                userSuspensionRepository.findById(response.id())
                        .orElseThrow();

        assertTrue(persistedSuspension.getActive());
        assertNull(persistedSuspension.getSuspensionEndsAt());
    }

    @Test
    void suspendUser_ShouldSuspendAccountUntilSpecifiedDate() {

        // H2 stores timestamps at microsecond precision.
        LocalDateTime endDate = LocalDateTime.now()
                .plusDays(7)
                .truncatedTo(ChronoUnit.MICROS);

        UserSuspensionRequestDto request =
                new UserSuspensionRequestDto(
                        "Temporary suspension for policy violation.",
                        endDate
                );

        UserSuspensionResponseDto response =
                adminService.suspendUser(
                        admin.getId(),
                        user.getId(),
                        request
                );

        assertNotNull(response);
        assertTrue(response.active());
        assertEquals(endDate, response.suspensionEndsAt());

        entityManager.flush();
        entityManager.clear();

        UserSuspension persistedSuspension =
                userSuspensionRepository.findById(response.id())
                        .orElseThrow();

        assertEquals(
                endDate,
                persistedSuspension.getSuspensionEndsAt()
        );
    }

    @Test
    void suspendUser_ShouldTrimSuspensionReason() {

        UserSuspensionRequestDto request =
                new UserSuspensionRequestDto(
                        "   Violation of platform rules.   ",
                        null
                );

        UserSuspensionResponseDto response =
                adminService.suspendUser(
                        admin.getId(),
                        user.getId(),
                        request
                );

        assertEquals(
                "Violation of platform rules.",
                response.reason()
        );
    }

    @Test
    void suspendUser_ShouldRejectBlankReason() {

        UserSuspensionRequestDto request =
                new UserSuspensionRequestDto(
                        "   ",
                        null
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> adminService.suspendUser(
                        admin.getId(),
                        user.getId(),
                        request
                )
        );
    }

    @Test
    void suspendUser_ShouldRejectNonAdministrator() {

        UserSuspensionRequestDto request =
                new UserSuspensionRequestDto(
                        "Violation of platform rules.",
                        null
                );

        assertThrows(
                SecurityException.class,
                () -> adminService.suspendUser(
                        user.getId(),
                        admin.getId(),
                        request
                )
        );
    }

    @Test
    void suspendUser_ShouldRejectAdministratorAccount() {

        UserSuspensionRequestDto request =
                new UserSuspensionRequestDto(
                        "Test suspension.",
                        null
                );

        assertThrows(
                IllegalStateException.class,
                () -> adminService.suspendUser(
                        admin.getId(),
                        admin.getId(),
                        request
                )
        );
    }

    @Test
    void suspendUser_ShouldRejectAlreadySuspendedAccount() {

        UserSuspensionRequestDto request =
                new UserSuspensionRequestDto(
                        "Violation of platform rules.",
                        null
                );

        adminService.suspendUser(
                admin.getId(),
                user.getId(),
                request
        );

        assertThrows(
                IllegalStateException.class,
                () -> adminService.suspendUser(
                        admin.getId(),
                        user.getId(),
                        request
                )
        );

        assertEquals(
                1,
                userSuspensionRepository.count()
        );
    }

    // =========================================================
    // USER REACTIVATION
    // =========================================================

    @Test
    void reactivateUser_ShouldReactivateSuspendedAccount() {

        UserSuspensionRequestDto request =
                new UserSuspensionRequestDto(
                        "Temporary suspension.",
                        null
                );

        UserSuspensionResponseDto suspension =
                adminService.suspendUser(
                        admin.getId(),
                        user.getId(),
                        request
                );

        UserSuspensionResponseDto response =
                adminService.reactivateUser(
                        admin.getId(),
                        user.getId()
                );

        assertNotNull(response);
        assertEquals(suspension.id(), response.id());
        assertFalse(response.active());
        assertNotNull(response.reactivatedAt());

        entityManager.flush();
        entityManager.clear();

        User persistedUser = userRepository
                .findById(user.getId())
                .orElseThrow();

        assertNotEquals(
                AccountStatus.SUSPENDED,
                persistedUser.getAccountStatus()
        );

        UserSuspension persistedSuspension =
                userSuspensionRepository
                        .findById(suspension.id())
                        .orElseThrow();

        assertFalse(persistedSuspension.getActive());
        assertNotNull(persistedSuspension.getReactivatedAt());
    }

    @Test
    void reactivateUser_ShouldRejectUserWithoutActiveSuspension() {

        assertThrows(
                IllegalStateException.class,
                () -> adminService.reactivateUser(
                        admin.getId(),
                        user.getId()
                )
        );
    }

    @Test
    void reactivateUser_ShouldRejectNonAdministrator() {

        assertThrows(
                SecurityException.class,
                () -> adminService.reactivateUser(
                        user.getId(),
                        admin.getId()
                )
        );
    }

    // =========================================================
    // SUSPENSION HISTORY
    // =========================================================

    @Test
    void getUserSuspensionHistory_ShouldReturnEmptyListWhenNoSuspensionsExist() {

        List<UserSuspensionResponseDto> history =
                adminService.getUserSuspensionHistory(
                        admin.getId(),
                        user.getId()
                );

        assertNotNull(history);
        assertTrue(history.isEmpty());
    }

    @Test
    void getUserSuspensionHistory_ShouldReturnSuspensionRecords() {

        UserSuspensionRequestDto request =
                new UserSuspensionRequestDto(
                        "Violation of platform rules.",
                        null
                );

        adminService.suspendUser(
                admin.getId(),
                user.getId(),
                request
        );

        List<UserSuspensionResponseDto> history =
                adminService.getUserSuspensionHistory(
                        admin.getId(),
                        user.getId()
                );

        assertEquals(1, history.size());
        assertEquals(
                "Violation of platform rules.",
                history.getFirst().reason()
        );
    }

    @Test
    void getUserSuspensionHistory_ShouldRejectNonAdministrator() {

        assertThrows(
                SecurityException.class,
                () -> adminService.getUserSuspensionHistory(
                        user.getId(),
                        admin.getId()
                )
        );
    }

    @Test
    void getUserSuspensionHistory_ShouldRejectUnknownUser() {

        assertThrows(
                IllegalArgumentException.class,
                () -> adminService.getUserSuspensionHistory(
                        admin.getId(),
                        999999L
                )
        );
    }

    // =========================================================
    // ACTIVE SUSPENSIONS
    // =========================================================

    @Test
    void getAllActiveSuspensions_ShouldReturnActiveSuspensions() {

        UserSuspensionRequestDto request =
                new UserSuspensionRequestDto(
                        "Violation of platform rules.",
                        null
                );

        adminService.suspendUser(
                admin.getId(),
                user.getId(),
                request
        );

        List<UserSuspensionResponseDto> suspensions =
                adminService.getAllActiveSuspensions(
                        admin.getId()
                );

        assertEquals(1, suspensions.size());
        assertTrue(suspensions.getFirst().active());
    }

    @Test
    void getAllActiveSuspensions_ShouldExcludeReactivatedSuspensions() {

        UserSuspensionRequestDto request =
                new UserSuspensionRequestDto(
                        "Temporary suspension.",
                        null
                );

        adminService.suspendUser(
                admin.getId(),
                user.getId(),
                request
        );

        adminService.reactivateUser(
                admin.getId(),
                user.getId()
        );

        List<UserSuspensionResponseDto> suspensions =
                adminService.getAllActiveSuspensions(
                        admin.getId()
                );

        assertTrue(suspensions.isEmpty());
    }

    @Test
    void getAllActiveSuspensions_ShouldRejectNonAdministrator() {

        assertThrows(
                SecurityException.class,
                () -> adminService.getAllActiveSuspensions(
                        user.getId()
                )
        );
    }
}
