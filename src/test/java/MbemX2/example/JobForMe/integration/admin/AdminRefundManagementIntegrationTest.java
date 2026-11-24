package MbemX2.example.JobForMe.integration.admin;




import MbemX2.example.JobForMe.Dto.Refund.RefundResponseDto;
import MbemX2.example.JobForMe.Entity.AdminAuditLog;
import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.RefundRequest;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.AdminAuditLogRepository;
import MbemX2.example.JobForMe.Repository.PaymentRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.RefundRequestRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Service.AdminService;
import MbemX2.example.JobForMe.enums.PaymentMethod;
import MbemX2.example.JobForMe.enums.RefundStatus;
import MbemX2.example.JobForMe.enums.RoleName;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AdminRefundManagementIntegrationTest {

    @Autowired
    private AdminService adminService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProviderProfileRepository providerProfileRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private RefundRequestRepository refundRequestRepository;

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
    void reviewRefundRequest_shouldApprovePendingRefundAndCreateAuditLog() {
        RefundRequest refundRequest = createRefundRequest();

        RefundResponseDto response = adminService.reviewRefundRequest(
                admin.getId(),
                refundRequest.getId(),
                RefundStatus.APPROVED,
                "Refund approved after reviewing the request.",
                "127.0.0.1"
        );

        entityManager.flush();
        entityManager.clear();

        RefundRequest persistedRefund = refundRequestRepository
                .findById(refundRequest.getId())
                .orElseThrow();

        List<AdminAuditLog> auditLogs =
                adminAuditLogRepository.findAllByOrderByCreatedAtDesc();

        assertEquals(RefundStatus.APPROVED, response.status());
        assertEquals(
                "Refund approved after reviewing the request.",
                response.adminResponse()
        );

        assertEquals(RefundStatus.APPROVED, persistedRefund.getRefundStatus());
        assertEquals(
                "Refund approved after reviewing the request.",
                persistedRefund.getAdminResponse()
        );
        assertNotNull(persistedRefund.getReviewedAt());

        assertEquals(1, auditLogs.size());
        assertEquals("APPROVE_REFUND", auditLogs.getFirst().getAction());
        assertEquals("REFUND_REQUEST", auditLogs.getFirst().getTargetType());
        assertEquals(refundRequest.getId(), auditLogs.getFirst().getTargetId());
        assertEquals("127.0.0.1", auditLogs.getFirst().getIpAddress());
    }

    @Test
    void reviewRefundRequest_shouldRejectPendingRefundAndCreateAuditLog() {
        RefundRequest refundRequest = createRefundRequest();

        RefundResponseDto response = adminService.reviewRefundRequest(
                admin.getId(),
                refundRequest.getId(),
                RefundStatus.REJECTED,
                "The submitted refund reason does not meet the requirements.",
                "192.168.1.10"
        );

        entityManager.flush();
        entityManager.clear();

        RefundRequest persistedRefund = refundRequestRepository
                .findById(refundRequest.getId())
                .orElseThrow();

        List<AdminAuditLog> auditLogs =
                adminAuditLogRepository.findAllByOrderByCreatedAtDesc();

        assertEquals(RefundStatus.REJECTED, response.status());
        assertEquals(
                "The submitted refund reason does not meet the requirements.",
                response.adminResponse()
        );

        assertEquals(RefundStatus.REJECTED, persistedRefund.getRefundStatus());
        assertNotNull(persistedRefund.getReviewedAt());

        assertEquals(1, auditLogs.size());
        assertEquals("REJECT_REFUND", auditLogs.getFirst().getAction());
        assertEquals(refundRequest.getId(), auditLogs.getFirst().getTargetId());
        assertEquals("192.168.1.10", auditLogs.getFirst().getIpAddress());
    }

    @Test
    void reviewRefundRequest_shouldRejectDecisionWhenDecisionIsNull() {
        RefundRequest refundRequest = createRefundRequest();

        assertThrows(
                IllegalArgumentException.class,
                () -> adminService.reviewRefundRequest(
                        admin.getId(),
                        refundRequest.getId(),
                        null,
                        "Response",
                        "127.0.0.1"
                )
        );

        assertEquals(
                RefundStatus.PENDING,
                refundRequestRepository.findById(refundRequest.getId())
                        .orElseThrow()
                        .getRefundStatus()
        );

        assertTrue(adminAuditLogRepository.findAll().isEmpty());
    }

    @Test
    void reviewRefundRequest_shouldRejectUnsupportedDecision() {
        RefundRequest refundRequest = createRefundRequest();

        assertThrows(
                IllegalArgumentException.class,
                () -> adminService.reviewRefundRequest(
                        admin.getId(),
                        refundRequest.getId(),
                        RefundStatus.COMPLETED,
                        "Response",
                        "127.0.0.1"
                )
        );

        assertEquals(
                RefundStatus.PENDING,
                refundRequestRepository.findById(refundRequest.getId())
                        .orElseThrow()
                        .getRefundStatus()
        );

        assertTrue(adminAuditLogRepository.findAll().isEmpty());
    }

    @Test
    void reviewRefundRequest_shouldRejectRefundWhenAdminResponseIsBlank() {
        RefundRequest refundRequest = createRefundRequest();

        assertThrows(
                IllegalArgumentException.class,
                () -> adminService.reviewRefundRequest(
                        admin.getId(),
                        refundRequest.getId(),
                        RefundStatus.REJECTED,
                        "   ",
                        "127.0.0.1"
                )
        );

        assertEquals(
                RefundStatus.PENDING,
                refundRequestRepository.findById(refundRequest.getId())
                        .orElseThrow()
                        .getRefundStatus()
        );

        assertTrue(adminAuditLogRepository.findAll().isEmpty());
    }

    @Test
    void reviewRefundRequest_shouldRejectNonAdministrator() {
        RefundRequest refundRequest = createRefundRequest();

        assertThrows(
                SecurityException.class,
                () -> adminService.reviewRefundRequest(
                        provider.getId(),
                        refundRequest.getId(),
                        RefundStatus.APPROVED,
                        "Approved",
                        "127.0.0.1"
                )
        );

        assertEquals(
                RefundStatus.PENDING,
                refundRequestRepository.findById(refundRequest.getId())
                        .orElseThrow()
                        .getRefundStatus()
        );

        assertTrue(adminAuditLogRepository.findAll().isEmpty());
    }

    @Test
    void reviewRefundRequest_shouldRejectUnknownAdministrator() {
        RefundRequest refundRequest = createRefundRequest();

        assertThrows(
                IllegalArgumentException.class,
                () -> adminService.reviewRefundRequest(
                        Long.MAX_VALUE,
                        refundRequest.getId(),
                        RefundStatus.APPROVED,
                        "Approved",
                        "127.0.0.1"
                )
        );

        assertEquals(
                RefundStatus.PENDING,
                refundRequestRepository.findById(refundRequest.getId())
                        .orElseThrow()
                        .getRefundStatus()
        );
    }

    @Test
    void reviewRefundRequest_shouldRejectUnknownRefundRequest() {
        assertThrows(
                IllegalArgumentException.class,
                () -> adminService.reviewRefundRequest(
                        admin.getId(),
                        Long.MAX_VALUE,
                        RefundStatus.APPROVED,
                        "Approved",
                        "127.0.0.1"
                )
        );

        assertTrue(adminAuditLogRepository.findAll().isEmpty());
    }

    @Test
    void reviewRefundRequest_shouldNotAllowReviewingAlreadyApprovedRefund() {
        RefundRequest refundRequest = createRefundRequest();

        adminService.reviewRefundRequest(
                admin.getId(),
                refundRequest.getId(),
                RefundStatus.APPROVED,
                "First approval",
                "127.0.0.1"
        );

        assertThrows(
                IllegalStateException.class,
                () -> adminService.reviewRefundRequest(
                        admin.getId(),
                        refundRequest.getId(),
                        RefundStatus.REJECTED,
                        "Second decision",
                        "127.0.0.1"
                )
        );

        assertEquals(
                RefundStatus.APPROVED,
                refundRequestRepository.findById(refundRequest.getId())
                        .orElseThrow()
                        .getRefundStatus()
        );

        assertEquals(1, adminAuditLogRepository.findAll().size());
    }

    private RefundRequest createRefundRequest() {
        Payment payment = Payment.create(
                providerProfile,
                PaymentMethod.MTN_MOBILE_MONEY,
                new BigDecimal("5000.00"),
                50,
                "REFUND-TEST-" + System.nanoTime(),
                "+237690000003"
        );

        payment = paymentRepository.save(payment);

        RefundRequest refundRequest = RefundRequest.create(
                providerProfile,
                payment,
                "I would like to request a refund for this payment."
        );

        return refundRequestRepository.save(refundRequest);
    }
}

