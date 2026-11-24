package MbemX2.example.JobForMe.Service;



import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.*;
import MbemX2.example.JobForMe.Dto.User.UserSuspensionRequestDto;
import MbemX2.example.JobForMe.Dto.User.UserSuspensionResponseDto;

import MbemX2.example.JobForMe.enums.RoleName;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserSuspensionService userSuspensionService;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private CreditPackageService creditPackageService;

    @Mock
    private JobRepository jobRepository;

    @Mock
    private RefundRequestRepository refundRequestRepository;

    @Mock
    private ProviderProfileRepository providerProfileRepository;

    @Mock
    private CreditTransactionRepository creditTransactionRepository;

    @Mock
    private AdminAuditLogRepository adminAuditLogRepository;

    @InjectMocks
    private AdminService adminService;

    private User admin;
    private User customer;

    @BeforeEach
    void setUp() {
        admin = User.createCustomer(
                "Admin User",
                "+237600000001",
                "admin@test.com"
        );

        admin.getRoles().add(RoleName.ADMIN);

        customer = User.createCustomer(
                "Customer User",
                "+237600000002",
                "customer@test.com"
        );
    }

    @Test
    void getAllUsers_ShouldThrowException_WhenUserDoesNotExist() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> adminService.getAllUsers(1L)
        );

        verify(userRepository).findById(1L);
    }

    @Test
    void getAllUsers_ShouldThrowException_WhenUserIsNotAdmin() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(customer));

        assertThrows(
                SecurityException.class,
                () -> adminService.getAllUsers(1L)
        );

        verify(userRepository, never()).findAll();
    }

    @Test
    void getAllUsers_ShouldReturnUsers_WhenUserIsAdmin() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(admin));

        when(userRepository.findAll())
                .thenReturn(java.util.List.of(admin, customer));

        assertDoesNotThrow(
                () -> adminService.getAllUsers(1L)
        );

        verify(userRepository).findAll();
    }

    @Test
    void getUserDetails_ShouldThrowException_WhenAdminDoesNotExist() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> adminService.getUserDetails(1L, 2L)
        );

        verify(userRepository, never()).findById(2L);
    }

    @Test
    void getUserDetails_ShouldThrowException_WhenUserIsNotAdmin() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(customer));

        assertThrows(
                SecurityException.class,
                () -> adminService.getUserDetails(1L, 2L)
        );

        verify(userRepository, never()).findById(2L);
    }

    @Test
    void getUserDetails_ShouldThrowException_WhenTargetUserDoesNotExist() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(admin));

        when(userRepository.findById(2L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalArgumentException.class,
                () -> adminService.getUserDetails(1L, 2L)
        );
    }

    @Test
    void suspendUser_ShouldDelegateToUserSuspensionService() {

        UserSuspensionRequestDto request = null;

        adminService.suspendUser(1L, 2L, request);

        verify(userSuspensionService).suspendUser(
                1L,
                2L,
                request
        );
    }

    @Test
    void reactivateUser_ShouldDelegateToUserSuspensionService() {

        adminService.reactivateUser(1L, 2L);

        verify(userSuspensionService).reactivateUser(1L, 2L);
    }

    @Test
    void getUserSuspensionHistory_ShouldThrowException_WhenUserIsNotAdmin() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(customer));

        assertThrows(
                SecurityException.class,
                () -> adminService.getUserSuspensionHistory(1L, 2L)
        );

        verify(userSuspensionService, never())
                .getSuspensionsByUser(anyLong());
    }

    @Test
    void getAllActiveSuspensions_ShouldThrowException_WhenUserIsNotAdmin() {

        when(userRepository.findById(1L))
                .thenReturn(Optional.of(customer));

        assertThrows(
                SecurityException.class,
                () -> adminService.getAllActiveSuspensions(1L)
        );

        verify(userSuspensionService, never())
                .getActiveSuspensions();
    }
}

