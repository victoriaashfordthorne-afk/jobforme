package MbemX2.example.JobForMe.Service;




import MbemX2.example.JobForMe.Dto.Admin.AdminAuditLogResponseDto;
import MbemX2.example.JobForMe.Entity.AdminAuditLog;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.AdminAuditLogRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.RoleName;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminAuditLogServiceTest {

    @Mock
    private AdminAuditLogRepository adminAuditLogRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private AdminAuditLogService adminAuditLogService;

    private User admin;
    private User normalUser;

    private final Long ADMIN_ID = 1L;
    private final Long USER_ID = 2L;
    private final Long AUDIT_LOG_ID = 10L;

    private final String ACTION = "SUSPEND_USER";
    private final String TARGET_TYPE = "USER";
    private final Long TARGET_ID = 25L;
    private final String DESCRIPTION =
            "Suspended a user for violating platform rules.";
    private final String IP_ADDRESS = "192.168.1.10";

    @BeforeEach
    void setUp() {
        admin = User.createCustomer(
                "Administrator",
                "+237600000001",
                "admin@example.com"
        );
        admin.getRoles().add(RoleName.ADMIN);

        normalUser = User.createCustomer(
                "Normal User",
                "+237600000002",
                "user@example.com"
        );
    }

    // --------------------------------------------------
    // RECORD ACTION
    // --------------------------------------------------

    @Test
    void recordActionShouldSucceed() {

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        when(adminAuditLogRepository.save(any(AdminAuditLog.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AdminAuditLogResponseDto response =
                adminAuditLogService.recordAction(
                        ADMIN_ID,
                        ACTION,
                        TARGET_TYPE,
                        TARGET_ID,
                        DESCRIPTION,
                        IP_ADDRESS
                );

        assertNotNull(response);
        assertEquals("Administrator", response.admin().fullName());
        assertEquals(ACTION, response.action());
        assertEquals(TARGET_TYPE, response.targetType());
        assertEquals(TARGET_ID, response.targetId());
        assertEquals(DESCRIPTION, response.description());
        assertEquals(IP_ADDRESS, response.ipAddress());

        verify(adminAuditLogRepository).save(any(AdminAuditLog.class));
    }

    @Test
    void recordActionShouldFailWhenAdminDoesNotExist() {

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> adminAuditLogService.recordAction(
                        ADMIN_ID,
                        ACTION,
                        TARGET_TYPE,
                        TARGET_ID,
                        DESCRIPTION,
                        IP_ADDRESS
                )
        );

        verifyNoInteractions(adminAuditLogRepository);
    }

    @Test
    void recordActionShouldFailWhenUserIsNotAdministrator() {

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(normalUser));

        assertThrows(
                SecurityException.class,
                () -> adminAuditLogService.recordAction(
                        ADMIN_ID,
                        ACTION,
                        TARGET_TYPE,
                        TARGET_ID,
                        DESCRIPTION,
                        IP_ADDRESS
                )
        );

        verifyNoInteractions(adminAuditLogRepository);
    }

    @Test
    void recordActionShouldFailWhenActionIsBlank() {

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        assertThrows(
                IllegalArgumentException.class,
                () -> adminAuditLogService.recordAction(
                        ADMIN_ID,
                        " ",
                        TARGET_TYPE,
                        TARGET_ID,
                        DESCRIPTION,
                        IP_ADDRESS
                )
        );

        verify(adminAuditLogRepository, never()).save(any());
    }

    @Test
    void recordActionShouldFailWhenTargetTypeIsBlank() {

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        assertThrows(
                IllegalArgumentException.class,
                () -> adminAuditLogService.recordAction(
                        ADMIN_ID,
                        ACTION,
                        " ",
                        TARGET_ID,
                        DESCRIPTION,
                        IP_ADDRESS
                )
        );

        verify(adminAuditLogRepository, never()).save(any());
    }

    @Test
    void recordActionShouldFailWhenDescriptionIsBlank() {

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        assertThrows(
                IllegalArgumentException.class,
                () -> adminAuditLogService.recordAction(
                        ADMIN_ID,
                        ACTION,
                        TARGET_TYPE,
                        TARGET_ID,
                        " ",
                        IP_ADDRESS
                )
        );

        verify(adminAuditLogRepository, never()).save(any());
    }

    // --------------------------------------------------
    // GET AUDIT LOG BY ID
    // --------------------------------------------------

    @Test
    void getAuditLogByIdShouldSucceed() {

        AdminAuditLog auditLog = AdminAuditLog.create(
                admin,
                ACTION,
                TARGET_TYPE,
                TARGET_ID,
                DESCRIPTION,
                IP_ADDRESS
        );

        when(adminAuditLogRepository.findById(AUDIT_LOG_ID))
                .thenReturn(Optional.of(auditLog));

        AdminAuditLogResponseDto response =
                adminAuditLogService.getAuditLogById(AUDIT_LOG_ID);

        assertNotNull(response);
        assertEquals(ACTION, response.action());
        assertEquals(TARGET_ID, response.targetId());
    }

    @Test
    void getAuditLogByIdShouldFailWhenLogDoesNotExist() {

        when(adminAuditLogRepository.findById(AUDIT_LOG_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> adminAuditLogService.getAuditLogById(AUDIT_LOG_ID)
        );
    }

    // --------------------------------------------------
    // GET LOGS BY ADMIN
    // --------------------------------------------------

    @Test
    void getLogsByAdminShouldSucceed() {

        AdminAuditLog auditLog = AdminAuditLog.create(
                admin,
                ACTION,
                TARGET_TYPE,
                TARGET_ID,
                DESCRIPTION,
                IP_ADDRESS
        );

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        when(adminAuditLogRepository.findByAdminOrderByCreatedAtDesc(admin))
                .thenReturn(List.of(auditLog));

        List<AdminAuditLogResponseDto> responses =
                adminAuditLogService.getLogsByAdmin(ADMIN_ID);

        assertEquals(1, responses.size());
        assertEquals(ACTION, responses.get(0).action());
    }

    @Test
    void getLogsByAdminShouldReturnEmptyList() {

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        when(adminAuditLogRepository.findByAdminOrderByCreatedAtDesc(admin))
                .thenReturn(List.of());

        List<AdminAuditLogResponseDto> responses =
                adminAuditLogService.getLogsByAdmin(ADMIN_ID);

        assertTrue(responses.isEmpty());
    }

    @Test
    void getLogsByAdminShouldFailWhenUserIsNotAdministrator() {

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(normalUser));

        assertThrows(
                SecurityException.class,
                () -> adminAuditLogService.getLogsByAdmin(ADMIN_ID)
        );

        verifyNoInteractions(adminAuditLogRepository);
    }

    // --------------------------------------------------
    // GET ALL AUDIT LOGS
    // --------------------------------------------------

    @Test
    void getAllAuditLogsWithoutAdminIdShouldSucceed() {

        AdminAuditLog auditLog = AdminAuditLog.create(
                admin,
                ACTION,
                TARGET_TYPE,
                TARGET_ID,
                DESCRIPTION,
                IP_ADDRESS
        );

        when(adminAuditLogRepository.findAllByOrderByCreatedAtDesc())
                .thenReturn(List.of(auditLog));

        List<AdminAuditLogResponseDto> responses =
                adminAuditLogService.getAllAuditLogs();

        assertEquals(1, responses.size());
        assertEquals(ACTION, responses.get(0).action());
    }

    @Test
    void getAllAuditLogsShouldReturnEmptyList() {

        when(adminAuditLogRepository.findAllByOrderByCreatedAtDesc())
                .thenReturn(List.of());

        List<AdminAuditLogResponseDto> responses =
                adminAuditLogService.getAllAuditLogs();

        assertTrue(responses.isEmpty());
    }

    @Test
    void getAllAuditLogsWithAdminIdShouldSucceed() {

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        when(adminAuditLogRepository.findAllByOrderByCreatedAtDesc())
                .thenReturn(List.of());

        List<AdminAuditLogResponseDto> responses =
                adminAuditLogService.getAllAuditLogs(ADMIN_ID);

        assertTrue(responses.isEmpty());
    }

    @Test
    void getAllAuditLogsWithAdminIdShouldRejectNonAdmin() {

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(normalUser));

        assertThrows(
                SecurityException.class,
                () -> adminAuditLogService.getAllAuditLogs(ADMIN_ID)
        );

        verify(adminAuditLogRepository, never())
                .findAllByOrderByCreatedAtDesc();
    }

    // --------------------------------------------------
    // GET AUDIT LOGS BY ANOTHER ADMIN
    // --------------------------------------------------

    @Test
    void getAuditLogsByAdminShouldSucceed() {

        User anotherAdmin = User.createCustomer(
                "Another Administrator",
                "+237600000003",
                "another@example.com"
        );
        anotherAdmin.getRoles().add(RoleName.ADMIN);

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(anotherAdmin));

        when(adminAuditLogRepository
                .findByAdminOrderByCreatedAtDesc(anotherAdmin))
                .thenReturn(List.of());

        List<AdminAuditLogResponseDto> responses =
                adminAuditLogService.getAuditLogsByAdmin(
                        ADMIN_ID,
                        USER_ID
                );

        assertTrue(responses.isEmpty());
    }

    @Test
    void getAuditLogsByAdminShouldRejectNormalTargetUser() {

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        when(userRepository.findById(USER_ID))
                .thenReturn(Optional.of(normalUser));

        assertThrows(
                SecurityException.class,
                () -> adminAuditLogService.getAuditLogsByAdmin(
                        ADMIN_ID,
                        USER_ID
                )
        );

        verify(adminAuditLogRepository, never())
                .findByAdminOrderByCreatedAtDesc(any(User.class));
    }

    // --------------------------------------------------
    // GET AUDIT LOG DETAILS
    // --------------------------------------------------

    @Test
    void getAuditLogDetailsShouldSucceed() {

        AdminAuditLog auditLog = AdminAuditLog.create(
                admin,
                ACTION,
                TARGET_TYPE,
                TARGET_ID,
                DESCRIPTION,
                IP_ADDRESS
        );

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(admin));

        when(adminAuditLogRepository.findById(AUDIT_LOG_ID))
                .thenReturn(Optional.of(auditLog));

        AdminAuditLogResponseDto response =
                adminAuditLogService.getAuditLogDetails(
                        ADMIN_ID,
                        AUDIT_LOG_ID
                );

        assertNotNull(response);
        assertEquals(ACTION, response.action());
    }

    @Test
    void getAuditLogDetailsShouldRejectNonAdmin() {

        when(userRepository.findById(ADMIN_ID))
                .thenReturn(Optional.of(normalUser));

        assertThrows(
                SecurityException.class,
                () -> adminAuditLogService.getAuditLogDetails(
                        ADMIN_ID,
                        AUDIT_LOG_ID
                )
        );

        verify(adminAuditLogRepository, never()).findById(anyLong());
    }
}

