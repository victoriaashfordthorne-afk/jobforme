package MbemX2.example.JobForMe.integration.refund;

import MbemX2.example.JobForMe.Dto.Refund.CompleteRefundRequestDto;
import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.RefundRequest;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.PaymentRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.RefundRequestRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Service.RefundService;
import MbemX2.example.JobForMe.enums.PaymentMethod;
import MbemX2.example.JobForMe.enums.RefundStatus;
import MbemX2.example.JobForMe.enums.RoleName;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Query 4 of the shipped read-only pre-check (refunds COMPLETED before step 4, without a REFUND
 * ledger entry), run against the in-memory H2 test database only. The query text is read from
 * db/manual/2026-11-25_step4_precheck_readonly.sql so the tested SQL is the SQL that is shipped.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class LegacyRefundReportQueryTest {

    private static final Path PRECHECK = Path.of("db", "manual", "2026-11-25_step4_precheck_readonly.sql");

    @Autowired private UserRepository userRepository;
    @Autowired private ProviderProfileRepository providerProfileRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private RefundRequestRepository refundRequestRepository;
    @Autowired private RefundService refundService;
    @Autowired private JdbcTemplate jdbc;

    private User admin;
    private ProviderProfile profile;
    private Payment legacyPayment;
    private RefundRequest legacyRefund;

    @BeforeEach
    void setUp() {
        admin = User.createCustomer("Legacy Admin", "+237690400001", "legacy.admin@example.com");
        admin.getRoles().add(RoleName.ADMIN);
        admin = userRepository.save(admin);

        User provider = userRepository.save(
                User.createCustomer("Legacy Provider", "+237690400002", "legacy.provider@example.com"));
        profile = ProviderProfile.create(provider, "Akwa", Set.of("PLUMBING"));
        ReflectionTestUtils.setField(profile, "creditsBalance", 10);
        profile = providerProfileRepository.save(profile);

        legacyPayment = Payment.create(profile, PaymentMethod.MTN_MOBILE_MONEY, new BigDecimal("5000.00"), 10,
                "JF-LEGACY01", "+237690400002");
        legacyPayment.confirm(admin, null);
        legacyPayment.markAsRefunded();
        legacyPayment = paymentRepository.save(legacyPayment);

        // A refund completed by the pre-step-4 code: COMPLETED, no completion details, no reversal.
        legacyRefund = RefundRequest.create(profile, legacyPayment, "Old refund.");
        ReflectionTestUtils.setField(legacyRefund, "refundStatus", RefundStatus.COMPLETED);
        legacyRefund = refundRequestRepository.saveAndFlush(legacyRefund);
    }

    /** Extracts query 4 (between the "-- 4." and "-- 5." comments), without comment lines. */
    private static String query4() throws IOException {
        String script = Files.readString(PRECHECK, StandardCharsets.UTF_8);
        int start = script.indexOf("-- 4.");
        int end = script.indexOf("-- 5.");
        assertTrue(start >= 0 && end > start, "query 4 markers not found in " + PRECHECK);

        return script.substring(start, end).lines()
                .filter(line -> !line.trim().startsWith("--"))
                .collect(Collectors.joining("\n"))
                .trim()
                .replaceAll(";\\s*$", "");
    }

    @Test
    void thePrecheckFileIsReadOnly() throws IOException {
        String script = Files.readString(PRECHECK, StandardCharsets.UTF_8).toUpperCase();

        assertTrue(script.contains("BEGIN TRANSACTION READ ONLY;"));
        assertTrue(script.trim().endsWith("ROLLBACK;"));
        for (String forbidden : List.of("INSERT ", "UPDATE ", "DELETE ", "ALTER ", "DROP ", "CREATE ", "TRUNCATE ")) {
            assertFalse(script.lines().filter(l -> !l.trim().startsWith("--")).anyMatch(l -> l.contains(forbidden)),
                    "the pre-check must not contain " + forbidden.trim());
        }
    }

    @Test
    void query4ListsALegacyCompletedRefundWithoutChangingAnything() throws IOException {
        List<Map<String, Object>> rows = jdbc.queryForList(query4());

        assertTrue(rows.stream().anyMatch(row -> legacyRefund.getId().equals(((Number) row.get("refund_id")).longValue())),
                "the legacy refund must be listed: " + rows);
        assertEquals(RefundStatus.COMPLETED,
                refundRequestRepository.findById(legacyRefund.getId()).orElseThrow().getRefundStatus());
        assertEquals(10, providerProfileRepository.findById(profile.getId()).orElseThrow().getCreditsBalance());
    }

    @Test
    void aLegacyCompletedRefundIsNeverCompletedAgain() {
        IllegalStateException conflict = assertThrows(IllegalStateException.class,
                () -> refundService.completeRefund(admin.getId(), legacyRefund.getId(),
                        new CompleteRefundRequestDto("LEGACY-PAYOUT", new BigDecimal("5000"), "XAF", null), "127.0.0.1"));

        assertEquals("This refund has already been completed with different details.", conflict.getMessage());
        assertEquals(10, providerProfileRepository.findById(profile.getId()).orElseThrow().getCreditsBalance());
    }
}
