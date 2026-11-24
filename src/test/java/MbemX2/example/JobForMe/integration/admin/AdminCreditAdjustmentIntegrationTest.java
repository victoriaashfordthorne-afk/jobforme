package MbemX2.example.JobForMe.integration.admin;




import MbemX2.example.JobForMe.Dto.Admin.CreditAdjustmentRequestDto;
import MbemX2.example.JobForMe.Dto.Credit.CreditTransactionResponseDto;
import MbemX2.example.JobForMe.Entity.AdminAuditLog;
import MbemX2.example.JobForMe.Entity.CreditTransaction;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.AdminAuditLogRepository;
import MbemX2.example.JobForMe.Repository.CreditTransactionRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Service.AdminService;
import MbemX2.example.JobForMe.enums.RoleName;
import MbemX2.example.JobForMe.enums.TransactionType;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AdminCreditAdjustmentIntegrationTest {

    @Autowired
    private AdminService adminService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProviderProfileRepository providerProfileRepository;

    @Autowired
    private CreditTransactionRepository creditTransactionRepository;

    @Autowired
    private AdminAuditLogRepository adminAuditLogRepository;

    @Autowired
    private EntityManager entityManager;

    private User admin;
    private User provider;
    private ProviderProfile providerProfile;

    @BeforeEach
    void setUp() {

        admin = User.createCustomer(
                "Test Administrator",
                "+237690000001",
                "admin@test.com"
        );

        admin.getRoles().add(RoleName.ADMIN);

        admin = userRepository.save(admin);

        provider = User.createCustomer(
                "Test Provider",
                "+237690000002",
                "provider@test.com"
        );

        provider.grantServiceProviderRole();

        provider = userRepository.save(provider);

        providerProfile = ProviderProfile.create(
                provider,
                "Bonamoussadi",
                Set.of("PLUMBING", "ELECTRICITY")
        );

        providerProfile = providerProfileRepository.save(providerProfile);
    }

    @Test
    @DisplayName("Administrator should successfully add credits to a provider")
    void shouldAddCreditsToProvider() {

        providerProfile.addCredits(10);
        providerProfileRepository.save(providerProfile);

        CreditAdjustmentRequestDto request =
                new CreditAdjustmentRequestDto(
                        5,
                        true,
                        "Promotional credits awarded."
                );

        CreditTransactionResponseDto response =
                adminService.adjustProviderCredits(
                        admin.getId(),
                        providerProfile.getId(),
                        request,
                        "192.168.1.10"
                );

        entityManager.flush();
        entityManager.clear();

        ProviderProfile updatedProfile =
                providerProfileRepository.findById(providerProfile.getId())
                        .orElseThrow();

        assertThat(updatedProfile.getCreditsBalance()).isEqualTo(15);

        assertThat(response).isNotNull();
        assertThat(response.creditAmount()).isEqualTo(5);
        assertThat(response.balanceAfter()).isEqualTo(15);
        assertThat(response.transactionType())
                .isEqualTo(TransactionType.ADMIN_ADJUSTMENT);

        assertThat(creditTransactionRepository.findAll())
                .hasSize(1);

        CreditTransaction transaction =
                creditTransactionRepository.findAll().getFirst();

        assertThat(transaction.getCreditAmount()).isEqualTo(5);
        assertThat(transaction.getBalanceAfter()).isEqualTo(15);
        assertThat(transaction.getTransactionType())
                .isEqualTo(TransactionType.ADMIN_ADJUSTMENT);
        assertThat(transaction.getDescription())
                .isEqualTo("Promotional credits awarded.");

        assertThat(adminAuditLogRepository.findAll())
                .hasSize(1);

        AdminAuditLog auditLog =
                adminAuditLogRepository.findAll().getFirst();

        assertThat(auditLog.getAdmin().getId()).isEqualTo(admin.getId());
        assertThat(auditLog.getAction())
                .isEqualTo("ADJUST_PROVIDER_CREDITS");
        assertThat(auditLog.getTargetType())
                .isEqualTo("PROVIDER_PROFILE");
        assertThat(auditLog.getTargetId())
                .isEqualTo(providerProfile.getId());
        assertThat(auditLog.getIpAddress())
                .isEqualTo("192.168.1.10");
        assertThat(auditLog.getDescription())
                .contains("Promotional credits awarded.");
        assertThat(auditLog.getCreatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Administrator should successfully deduct credits from a provider")
    void shouldDeductCreditsFromProvider() {

        providerProfile.addCredits(10);
        providerProfileRepository.save(providerProfile);

        CreditAdjustmentRequestDto request =
                new CreditAdjustmentRequestDto(
                        4,
                        false,
                        "Penalty for policy violation."
                );

        CreditTransactionResponseDto response =
                adminService.adjustProviderCredits(
                        admin.getId(),
                        providerProfile.getId(),
                        request,
                        "192.168.1.20"
                );

        entityManager.flush();
        entityManager.clear();

        ProviderProfile updatedProfile =
                providerProfileRepository.findById(providerProfile.getId())
                        .orElseThrow();

        assertThat(updatedProfile.getCreditsBalance()).isEqualTo(6);

        assertThat(response.creditAmount()).isEqualTo(-4);
        assertThat(response.balanceAfter()).isEqualTo(6);

        CreditTransaction transaction =
                creditTransactionRepository.findAll().getFirst();

        assertThat(transaction.getCreditAmount()).isEqualTo(-4);
        assertThat(transaction.getBalanceAfter()).isEqualTo(6);
        assertThat(transaction.getDescription())
                .isEqualTo("Penalty for policy violation.");

        AdminAuditLog auditLog =
                adminAuditLogRepository.findAll().getFirst();

        assertThat(auditLog.getAction())
                .isEqualTo("ADJUST_PROVIDER_CREDITS");
        assertThat(auditLog.getIpAddress())
                .isEqualTo("192.168.1.20");
    }

    @Test
    @DisplayName("Should reject credit deductions when the provider has insufficient credits")
    void shouldRejectDeductionWhenCreditsAreInsufficient() {

        providerProfile.addCredits(3);
        providerProfileRepository.save(providerProfile);

        CreditAdjustmentRequestDto request =
                new CreditAdjustmentRequestDto(
                        10,
                        false,
                        "Administrative adjustment."
                );

        assertThatThrownBy(() ->
                adminService.adjustProviderCredits(
                        admin.getId(),
                        providerProfile.getId(),
                        request,
                        "192.168.1.30"
                )
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Insufficient credits to apply for this job.");

        assertThat(providerProfile.getCreditsBalance()).isEqualTo(3);

        assertThat(creditTransactionRepository.findAll()).isEmpty();
        assertThat(adminAuditLogRepository.findAll()).isEmpty();
    }

    @Test
    @DisplayName("Should reject a credit adjustment with zero credits")
    void shouldRejectZeroCreditAdjustment() {

        CreditAdjustmentRequestDto request =
                new CreditAdjustmentRequestDto(
                        0,
                        true,
                        "Invalid adjustment."
                );

        assertThatThrownBy(() ->
                adminService.adjustProviderCredits(
                        admin.getId(),
                        providerProfile.getId(),
                        request,
                        "192.168.1.40"
                )
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(
                        "Credit adjustment amount must be greater than zero."
                );

        assertThat(creditTransactionRepository.findAll()).isEmpty();
        assertThat(adminAuditLogRepository.findAll()).isEmpty();
    }

    @Test
    @DisplayName("Should reject a credit adjustment with a null amount")
    void shouldRejectNullCreditAmount() {

        CreditAdjustmentRequestDto request =
                new CreditAdjustmentRequestDto(
                        null,
                        true,
                        "Invalid adjustment."
                );

        assertThatThrownBy(() ->
                adminService.adjustProviderCredits(
                        admin.getId(),
                        providerProfile.getId(),
                        request,
                        "192.168.1.50"
                )
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(
                        "Credit adjustment amount must be greater than zero."
                );

        assertThat(creditTransactionRepository.findAll()).isEmpty();
        assertThat(adminAuditLogRepository.findAll()).isEmpty();
    }

    @Test
    @DisplayName("Should reject a credit adjustment with no specified direction")
    void shouldRejectNullAdjustmentDirection() {

        CreditAdjustmentRequestDto request =
                new CreditAdjustmentRequestDto(
                        5,
                        null,
                        "Invalid adjustment."
                );

        assertThatThrownBy(() ->
                adminService.adjustProviderCredits(
                        admin.getId(),
                        providerProfile.getId(),
                        request,
                        "192.168.1.60"
                )
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(
                        "Specify whether credits should be added or deducted."
                );

        assertThat(creditTransactionRepository.findAll()).isEmpty();
        assertThat(adminAuditLogRepository.findAll()).isEmpty();
    }

    @Test
    @DisplayName("A normal customer should not be allowed to adjust provider credits")
    void shouldRejectCreditAdjustmentByNonAdministrator() {

        User customer = User.createCustomer(
                "Normal Customer",
                "+237690000003",
                "customer@test.com"
        );

        customer = userRepository.save(customer);

        Long customerId = customer.getId();

        CreditAdjustmentRequestDto request =
                new CreditAdjustmentRequestDto(
                        5,
                        true,
                        "Unauthorized adjustment."
                );

        assertThatThrownBy(() ->
                adminService.adjustProviderCredits(
                        customerId,
                        providerProfile.getId(),
                        request,
                        "192.168.1.70"
                )
        )
                .isInstanceOf(SecurityException.class)
                .hasMessage(
                        "Only administrators can perform this operation."
                );

        assertThat(providerProfile.getCreditsBalance()).isZero();
        assertThat(creditTransactionRepository.findAll()).isEmpty();
        assertThat(adminAuditLogRepository.findAll()).isEmpty();
    }

    @Test
    @DisplayName("Should reject credit adjustment when the administrator does not exist")
    void shouldRejectUnknownAdministrator() {

        CreditAdjustmentRequestDto request =
                new CreditAdjustmentRequestDto(
                        5,
                        true,
                        "Test adjustment."
                );

        assertThatThrownBy(() ->
                adminService.adjustProviderCredits(
                        999999L,
                        providerProfile.getId(),
                        request,
                        "192.168.1.80"
                )
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("User not found.");

        assertThat(creditTransactionRepository.findAll()).isEmpty();
        assertThat(adminAuditLogRepository.findAll()).isEmpty();
    }

    @Test
    @DisplayName("Should reject credit adjustment when the provider profile does not exist")
    void shouldRejectUnknownProviderProfile() {

        CreditAdjustmentRequestDto request =
                new CreditAdjustmentRequestDto(
                        5,
                        true,
                        "Test adjustment."
                );

        assertThatThrownBy(() ->
                adminService.adjustProviderCredits(
                        admin.getId(),
                        999999L,
                        request,
                        "192.168.1.90"
                )
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Provider profile not found.");

        assertThat(creditTransactionRepository.findAll()).isEmpty();
        assertThat(adminAuditLogRepository.findAll()).isEmpty();
    }
}

