package MbemX2.example.JobForMe.integration.Controller;

import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.RefundRequest;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.PaymentRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
import MbemX2.example.JobForMe.Repository.RefundRequestRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Security.JwtService;
import MbemX2.example.JobForMe.enums.PaymentMethod;
import MbemX2.example.JobForMe.enums.RoleName;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Step 4 refund endpoints through the real HTTP layer, security (real JWTs) and error handling.
 * Each test is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RefundEndpointsWebTest {

    private static final String COMPLETE_BODY =
            "{\"refundOperatorTransactionId\":\"momo payout 77\",\"amountRefunded\":4000,\"currency\":\"XAF\",\"note\":\"Sent.\"}";

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository userRepository;
    @Autowired private ProviderProfileRepository providerProfileRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private RefundRequestRepository refundRequestRepository;

    private User admin;
    private User provider;
    private User otherProvider;
    private ProviderProfile profile;
    private Payment payment;

    @BeforeEach
    void setUp() {
        admin = User.createCustomer("Refund Web Admin", "+237690500001", "refund.web.admin@example.com");
        admin.getRoles().add(RoleName.ADMIN);
        admin = userRepository.save(admin);

        provider = providerUser("Refund Web Provider", "+237690500002", "refund.web.provider@example.com");
        otherProvider = providerUser("Other Web Provider", "+237690500003", "refund.web.other@example.com");

        profile = ProviderProfile.create(provider, "Akwa", Set.of("PLUMBING"));
        ReflectionTestUtils.setField(profile, "creditsBalance", 8);
        profile = providerProfileRepository.save(profile);
        providerProfileRepository.save(ProviderProfile.create(otherProvider, "Deido", Set.of("PAINTING")));

        // A confirmed payment of 4000 XAF for 8 credits.
        Payment newPayment = Payment.create(profile, PaymentMethod.MTN_MOBILE_MONEY, new BigDecimal("4000.00"), 8,
                "JF-WEBREF22", "+237690500002");
        newPayment.confirm(admin, null);
        payment = paymentRepository.save(newPayment);
    }

    private User providerUser(String name, String phone, String email) {
        User user = User.createCustomer(name, phone, email);
        user.grantServiceProviderRole();
        return userRepository.save(user);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user.getId(), user.getPhoneNumber(),
                user.getRoles().stream().map(Enum::name).toList());
    }

    private RefundRequest pendingRefund() {
        return refundRequestRepository.save(RefundRequest.create(profile, payment, "Bought by mistake."));
    }

    private RefundRequest approvedRefund() {
        RefundRequest refund = RefundRequest.create(profile, payment, "Bought by mistake.");
        refund.approve(admin, "Verified.");
        return refundRequestRepository.save(refund);
    }

    private ResultActions patchJson(String url, User user, String body, Object... vars) throws Exception {
        return mockMvc.perform(patch(url, vars).header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    // ================================================================ provider request

    @Test
    void theProviderRequestsARefundAndSeesTheNewFields() throws Exception {
        mockMvc.perform(post("/api/refunds").header("Authorization", bearer(provider))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentId\":" + payment.getId() + ",\"reason\":\"Bought by mistake.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.paymentId").value(payment.getId()))
                .andExpect(jsonPath("$.amount").value(4000.00))
                .andExpect(jsonPath("$.paymentTransactionReference").value("JF-WEBREF22"))
                .andExpect(jsonPath("$.creditsToReverse").value(8))
                .andExpect(jsonPath("$.completedAt").doesNotExist());

        mockMvc.perform(get("/api/refunds/me").header("Authorization", bearer(provider)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].paymentTransactionReference").value("JF-WEBREF22"));
    }

    @Test
    void anotherProviderCannotRequestARefundForThePayment() throws Exception {
        mockMvc.perform(post("/api/refunds").header("Authorization", bearer(otherProvider))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentId\":" + payment.getId() + ",\"reason\":\"Not mine.\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void aSecondRequestForThePaymentIsAConflict() throws Exception {
        pendingRefund();

        mockMvc.perform(post("/api/refunds").header("Authorization", bearer(provider))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentId\":" + payment.getId() + ",\"reason\":\"Again.\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A refund request already exists for this payment."));
    }

    // ================================================================ approve / reject / review

    @Test
    void approvalRequiresAReasonOnBothRoutes() throws Exception {
        RefundRequest refund = pendingRefund();

        mockMvc.perform(patch("/api/refunds/{id}/approve", refund.getId()).header("Authorization", bearer(admin)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/refunds/{id}/approve", refund.getId()).param("adminResponse", "  ")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isBadRequest());

        patchJson("/api/admin/refunds/{id}/review", admin, "{\"decision\":\"APPROVED\"}", refund.getId())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.adminResponse").value("A reason for the decision is required."));
    }

    @Test
    void theApproveRouteAndTheReviewRouteBothApproveWithAReason() throws Exception {
        RefundRequest first = pendingRefund();

        mockMvc.perform(patch("/api/refunds/{id}/approve", first.getId()).param("adminResponse", "Verified.")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.adminResponse").value("Verified."));

        // Approving again is a conflict, on either route.
        mockMvc.perform(patch("/api/refunds/{id}/approve", first.getId()).param("adminResponse", "Again.")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isConflict());
        patchJson("/api/admin/refunds/{id}/review", admin,
                "{\"decision\":\"APPROVED\",\"adminResponse\":\"Again.\"}", first.getId())
                .andExpect(status().isConflict());
    }

    @Test
    void rejectionThroughTheReviewRoute() throws Exception {
        RefundRequest refund = pendingRefund();

        patchJson("/api/admin/refunds/{id}/review", admin,
                "{\"decision\":\"REJECTED\",\"adminResponse\":\"Credits already used.\"}", refund.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
    }

    // ================================================================ cancel

    @Test
    void cancelIsDistinctFromRejectionAndNeedsAReason() throws Exception {
        RefundRequest pending = pendingRefund();

        patchJson("/api/refunds/{id}/cancel", admin, "{\"reason\":\"Too early.\"}", pending.getId())
                .andExpect(status().isConflict());

        RefundRequest approved = refundRequestRepository.findById(pending.getId()).orElseThrow();
        approved.approve(admin, "Verified.");
        refundRequestRepository.saveAndFlush(approved);

        patchJson("/api/refunds/{id}/cancel", admin, "{\"reason\":\"\"}", approved.getId())
                .andExpect(status().isBadRequest());

        patchJson("/api/refunds/{id}/cancel", admin, "{\"reason\":\"Could not be sent.\"}", approved.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancellationReason").value("Could not be sent."))
                .andExpect(jsonPath("$.adminResponse").value("Verified."));

        mockMvc.perform(get("/api/admin/refunds/status/CANCELLED").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("CANCELLED"));
    }

    // ================================================================ complete

    @Test
    void completeRequiresABody() throws Exception {
        RefundRequest refund = approvedRefund();

        mockMvc.perform(patch("/api/refunds/{id}/complete", refund.getId()).header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());

        patchJson("/api/refunds/{id}/complete", admin, "{\"amountRefunded\":4000,\"currency\":\"XAF\"}", refund.getId())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.refundOperatorTransactionId").exists());
    }

    @Test
    void completeReversesTheCreditsAndRepeatsSafely() throws Exception {
        RefundRequest refund = approvedRefund();

        patchJson("/api/refunds/{id}/complete", admin, COMPLETE_BODY, refund.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.refundOperatorTransactionId").value("MOMOPAYOUT77"))
                .andExpect(jsonPath("$.refundedAmount").value(4000))
                .andExpect(jsonPath("$.refundedCurrency").value("XAF"))
                .andExpect(jsonPath("$.completionNote").value("Sent."))
                .andExpect(jsonPath("$.completedAt").exists())
                .andExpect(jsonPath("$.reviewedAt").exists());

        mockMvc.perform(get("/api/credits/me/balance").header("Authorization", bearer(provider)))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string("0"));

        mockMvc.perform(get("/api/payments/me").header("Authorization", bearer(provider)))
                .andExpect(jsonPath("$[0].paymentStatus").value("REFUNDED"))
                .andExpect(jsonPath("$[0].refundedAt").exists());

        // Same details again: 200, nothing changes.
        patchJson("/api/refunds/{id}/complete", admin,
                "{\"refundOperatorTransactionId\":\"MOMOPAYOUT77\",\"amountRefunded\":\"4000.00\",\"currency\":\"xaf\"}",
                refund.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        mockMvc.perform(get("/api/credits/me/balance").header("Authorization", bearer(provider)))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string("0"));

        // Different details: 409.
        patchJson("/api/refunds/{id}/complete", admin,
                "{\"refundOperatorTransactionId\":\"OTHER-PAYOUT\",\"amountRefunded\":4000,\"currency\":\"XAF\"}",
                refund.getId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This refund has already been completed with different details."));

        // A completed refund cannot be cancelled.
        patchJson("/api/refunds/{id}/cancel", admin, "{\"reason\":\"Too late.\"}", refund.getId())
                .andExpect(status().isConflict());
    }

    @Test
    void completeRefusesAnotherCurrencyAWrongAmountAndAPendingRefund() throws Exception {
        RefundRequest pending = pendingRefund();
        patchJson("/api/refunds/{id}/complete", admin, COMPLETE_BODY, pending.getId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Only approved refunds can be completed."));

        RefundRequest approved = refundRequestRepository.findById(pending.getId()).orElseThrow();
        approved.approve(admin, "Verified.");
        refundRequestRepository.saveAndFlush(approved);

        patchJson("/api/refunds/{id}/complete", admin,
                "{\"refundOperatorTransactionId\":\"P-1234\",\"amountRefunded\":4000,\"currency\":\"EUR\"}", approved.getId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Refunds are only made in XAF."));

        patchJson("/api/refunds/{id}/complete", admin,
                "{\"refundOperatorTransactionId\":\"P-1234\",\"amountRefunded\":3999,\"currency\":\"XAF\"}", approved.getId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("Partial refunds are not supported")));
    }

    @Test
    void providersCannotDecideOrComplete() throws Exception {
        RefundRequest refund = approvedRefund();

        mockMvc.perform(patch("/api/refunds/{id}/approve", refund.getId()).param("adminResponse", "x")
                        .header("Authorization", bearer(provider)))
                .andExpect(status().isForbidden());
        patchJson("/api/refunds/{id}/cancel", provider, "{\"reason\":\"x\"}", refund.getId())
                .andExpect(status().isForbidden());
        patchJson("/api/refunds/{id}/complete", provider, COMPLETE_BODY, refund.getId())
                .andExpect(status().isForbidden());
        patchJson("/api/admin/refunds/{id}/review", provider,
                "{\"decision\":\"APPROVED\",\"adminResponse\":\"x\"}", refund.getId())
                .andExpect(status().isForbidden());
    }

    @Test
    void anUnknownRefundIsNotFound() throws Exception {
        patchJson("/api/refunds/{id}/complete", admin, COMPLETE_BODY, 999_999L)
                .andExpect(status().isNotFound());
        patchJson("/api/refunds/{id}/cancel", admin, "{\"reason\":\"x\"}", 999_999L)
                .andExpect(status().isNotFound());
    }

    // ================================================================ documentation

    @Test
    void theRefundEndpointsAreDocumentedInOpenApi() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/refunds/{refundRequestId}/cancel'].patch.summary").exists())
                .andExpect(jsonPath("$.paths['/api/refunds/{refundRequestId}/complete'].patch.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/refunds/{refundRequestId}/approve'].patch.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/admin/refunds/{refundRequestId}/review'].patch.responses['409']").exists())
                .andExpect(jsonPath("$.components.schemas.CompleteRefundRequestDto.required", hasItem("currency")))
                .andExpect(jsonPath("$.components.schemas.CompleteRefundRequestDto.required", hasItem("amountRefunded")))
                .andExpect(jsonPath("$.components.schemas.CancelRefundRequestDto.required", hasItem("reason")))
                .andExpect(jsonPath("$.components.schemas.RefundReviewRequestDto.required", hasItem("adminResponse")));
    }
}
