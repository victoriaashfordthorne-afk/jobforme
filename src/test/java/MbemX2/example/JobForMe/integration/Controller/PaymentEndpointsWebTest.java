package MbemX2.example.JobForMe.integration.Controller;

import MbemX2.example.JobForMe.Entity.CreditPackage;
import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.Entity.ProviderProfile;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.CreditPackageRepository;
import MbemX2.example.JobForMe.Repository.PaymentRepository;
import MbemX2.example.JobForMe.Repository.ProviderProfileRepository;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Step 3 endpoints through the real HTTP layer, security (real JWTs) and error handling.
 *
 * <p>Runs with the REAL, empty payment configuration: both methods are unavailable, so creating
 * a payment returns 503 and the instructions show no details. Payments needed for the other
 * endpoints are inserted directly. Each test is rolled back.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PaymentEndpointsWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository userRepository;
    @Autowired private ProviderProfileRepository providerProfileRepository;
    @Autowired private CreditPackageRepository creditPackageRepository;
    @Autowired private PaymentRepository paymentRepository;

    private User admin;
    private User provider;
    private User otherProvider;
    private ProviderProfile providerProfile;
    private CreditPackage creditPackage;
    private Payment payment;

    @BeforeEach
    void setUp() {
        admin = User.createCustomer("Web Admin", "+237690200001", "web.admin@example.com");
        admin.getRoles().add(RoleName.ADMIN);
        admin = userRepository.save(admin);

        provider = providerUser("Web Provider", "+237690200002", "web.provider@example.com");
        otherProvider = providerUser("Other Provider", "+237690200003", "web.other@example.com");

        providerProfile = providerProfileRepository.save(ProviderProfile.create(provider, "Akwa", Set.of("PLUMBING")));
        providerProfileRepository.save(ProviderProfile.create(otherProvider, "Deido", Set.of("PAINTING")));

        creditPackage = creditPackageRepository.save(
                CreditPackage.create("Web Pack", "Four credits.", 4, new BigDecimal("2000.00")));

        payment = paymentRepository.save(Payment.create(providerProfile, PaymentMethod.MTN_MOBILE_MONEY,
                new BigDecimal("2000.00"), 4, "JF-WEBTEST2", "+237690200002"));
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

    private ResultActions submitProof(User user, Long paymentId, String body) throws Exception {
        return mockMvc.perform(patch("/api/payments/{id}/proof", paymentId)
                .header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions confirm(User user, Long paymentId, String body) throws Exception {
        return mockMvc.perform(patch("/api/admin/payments/{id}/confirm", paymentId)
                .header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions reject(User user, Long paymentId, String body) throws Exception {
        return mockMvc.perform(patch("/api/admin/payments/{id}/reject", paymentId)
                .header("Authorization", bearer(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    // ================================================================ instructions and 503

    @Test
    void instructionsShowBothMethodsUnavailableWhileNothingIsConfigured() throws Exception {
        mockMvc.perform(get("/api/payments/instructions").header("Authorization", bearer(provider)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].available").value(false))
                .andExpect(jsonPath("$[0].accountNumber").value(nullValue()))
                .andExpect(jsonPath("$[1].available").value(false))
                .andExpect(jsonPath("$[1].accountName").value(nullValue()));
    }

    @Test
    void creatingAPaymentIs503WhileTheMethodIsNotConfigured() throws Exception {
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", bearer(provider))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"paymentMethod\":\"MTN_MOBILE_MONEY\",\"paymentPhoneNumber\":\"+237690200002\","
                                + "\"creditPackageId\":" + creditPackage.getId() + "}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.message").value("Payment by MTN Mobile Money is not available yet."));
    }

    @Test
    void instructionsAreForProvidersOnly() throws Exception {
        mockMvc.perform(get("/api/payments/instructions").header("Authorization", bearer(admin)))
                .andExpect(status().isForbidden());
    }

    // ================================================================ proof and history

    @Test
    void theOwnerSubmitsTheOperatorIdAndSeesItInTheExistingResponseFormat() throws Exception {
        submitProof(provider, payment.getId(), "{\"operatorTransactionId\":\" mp 2411.web1 \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(payment.getId()))
                .andExpect(jsonPath("$.paymentMethod").value("MTN_MOBILE_MONEY"))
                .andExpect(jsonPath("$.paymentStatus").value("PENDING"))
                .andExpect(jsonPath("$.amount").value(2000.00))
                .andExpect(jsonPath("$.creditsToReceive").value(4))
                .andExpect(jsonPath("$.transactionReference").value("JF-WEBTEST2"))
                .andExpect(jsonPath("$.paymentPhoneNumber").value("+237690200002"))
                .andExpect(jsonPath("$.operatorTransactionId").value("MP2411.WEB1"))
                .andExpect(jsonPath("$.proofSubmittedAt").exists());
    }

    @Test
    void anotherProviderCannotSubmitForThePayment() throws Exception {
        submitProof(otherProvider, payment.getId(), "{\"operatorTransactionId\":\"MP-123456\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message")
                        .value("You cannot submit a transaction ID for another provider's payment."));
    }

    @Test
    void aMissingOrBadlyFormattedIdIs400() throws Exception {
        submitProof(provider, payment.getId(), "{\"operatorTransactionId\":\"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.operatorTransactionId").exists());

        submitProof(provider, payment.getId(), "{\"operatorTransactionId\":\"AB#1\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void anIdAlreadyUsedByAnotherPaymentIs409() throws Exception {
        Payment otherPayment = paymentRepository.save(Payment.create(providerProfile, PaymentMethod.MTN_MOBILE_MONEY,
                new BigDecimal("2000.00"), 4, "JF-WEBTEST3", "+237690200002"));

        submitProof(provider, payment.getId(), "{\"operatorTransactionId\":\"MP-USED-1\"}").andExpect(status().isOk());

        submitProof(provider, otherPayment.getId(), "{\"operatorTransactionId\":\"mp-used-1\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("This transaction ID has already been used."));
    }

    @Test
    void anUnknownPaymentIs404() throws Exception {
        submitProof(provider, 999_999L, "{\"operatorTransactionId\":\"MP-123456\"}")
                .andExpect(status().isNotFound());
    }

    @Test
    void providersSeeTheirOwnPaymentHistory() throws Exception {
        mockMvc.perform(get("/api/payments/me").header("Authorization", bearer(provider)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].transactionReference").value("JF-WEBTEST2"));

        mockMvc.perform(get("/api/payments/me").header("Authorization", bearer(otherProvider)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    // ================================================================ admin confirm and reject

    @Test
    void adminConfirmsThenAConfirmationRepeatReturnsTheSameState() throws Exception {
        submitProof(provider, payment.getId(), "{\"operatorTransactionId\":\"MP-CONF-1\"}").andExpect(status().isOk());

        confirm(admin, payment.getId(), "{\"amountReceived\":2000}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("SUCCESSFUL"))
                .andExpect(jsonPath("$.paidAt").exists())
                .andExpect(jsonPath("$.reviewedAt").exists());

        confirm(admin, payment.getId(), "{\"amountReceived\":2000}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("SUCCESSFUL"));

        // The 4 credits were added once, not twice.
        mockMvc.perform(get("/api/credits/me/balance").header("Authorization", bearer(provider)))
                .andExpect(status().isOk())
                .andExpect(content().string("4"));
    }

    @Test
    void confirmationRequiresTheAmountReceived() throws Exception {
        confirm(admin, payment.getId(), "{\"operatorTransactionId\":\"MP-CONF-2\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.amountReceived").value("The amount received is required."));
    }

    @Test
    void aWrongAmountIs409() throws Exception {
        confirm(admin, payment.getId(), "{\"operatorTransactionId\":\"MP-CONF-3\",\"amountReceived\":1999}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("does not match")));
    }

    @Test
    void providersCannotConfirmOrReject() throws Exception {
        confirm(provider, payment.getId(), "{\"operatorTransactionId\":\"MP-CONF-4\",\"amountReceived\":2000}")
                .andExpect(status().isForbidden());
        reject(provider, payment.getId(), "{\"reason\":\"Not allowed.\"}")
                .andExpect(status().isForbidden());
    }

    @Test
    void confirmingAnUnknownPaymentIs404() throws Exception {
        confirm(admin, 999_999L, "{\"operatorTransactionId\":\"MP-CONF-5\",\"amountReceived\":2000}")
                .andExpect(status().isNotFound());
    }

    @Test
    void adminRejectsThenARejectedPaymentCannotBeConfirmed() throws Exception {
        reject(admin, payment.getId(), "{\"reason\":\"No matching payment on the statement.\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("FAILED"))
                .andExpect(jsonPath("$.reviewNote").value("No matching payment on the statement."));

        confirm(admin, payment.getId(), "{\"operatorTransactionId\":\"MP-REJ-1\",\"amountReceived\":2000}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A FAILED payment cannot be confirmed."));
    }

    @Test
    void aConfirmedPaymentCannotBeRejected() throws Exception {
        confirm(admin, payment.getId(), "{\"operatorTransactionId\":\"MP-CONF-6\",\"amountReceived\":2000}")
                .andExpect(status().isOk());

        reject(admin, payment.getId(), "{\"reason\":\"Changed my mind.\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("A SUCCESSFUL payment cannot be rejected."));
    }

    @Test
    void rejectionRequiresAReason() throws Exception {
        reject(admin, payment.getId(), "{\"reason\":\"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.validationErrors.reason").exists());
    }

    // ================================================================ documentation

    @Test
    void theNewEndpointsAreDocumentedInOpenApi() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/payments/instructions'].get.summary").exists())
                .andExpect(jsonPath("$.paths['/api/payments/me'].get.summary").exists())
                .andExpect(jsonPath("$.paths['/api/payments/{paymentId}/proof'].patch.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/admin/payments/{paymentId}/confirm'].patch.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/admin/payments/{paymentId}/reject'].patch.responses['409']").exists())
                .andExpect(jsonPath("$.paths['/api/payments'].post.responses['503']").exists())
                .andExpect(jsonPath("$.components.schemas.ConfirmPaymentRequestDto.required",
                        org.hamcrest.Matchers.hasItem("amountReceived")));
    }
}
