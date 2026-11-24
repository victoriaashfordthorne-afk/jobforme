package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Config.ManualPaymentProperties;
import MbemX2.example.JobForMe.Config.ManualPaymentProperties.MethodDetails;
import MbemX2.example.JobForMe.Dto.Payment.PaymentInstructionsResponseDto;
import MbemX2.example.JobForMe.enums.PaymentMethod;
import MbemX2.example.JobForMe.exception.ServiceUnavailableException;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Values below are test-only placeholders, not real payment details. */
class PaymentInstructionsServiceTest {

    private static final MethodDetails EMPTY = new MethodDetails("", "", "", "");

    @Test
    void withNothingConfiguredBothMethodsAreUnavailableAndShowNoDetails() {
        PaymentInstructionsService service =
                new PaymentInstructionsService(new ManualPaymentProperties(EMPTY, EMPTY));

        List<PaymentInstructionsResponseDto> instructions = service.getInstructions();

        assertEquals(2, instructions.size());
        for (PaymentInstructionsResponseDto method : instructions) {
            assertFalse(method.available());
            assertNull(method.accountName());
            assertNull(method.accountNumber());
            assertNull(method.instructionsFr());
            assertNull(method.instructionsEn());
        }
    }

    @Test
    void missingConfigurationSectionsAreTreatedAsUnavailable() {
        PaymentInstructionsService service =
                new PaymentInstructionsService(new ManualPaymentProperties(null, null));

        assertFalse(service.isAvailable(PaymentMethod.MTN_MOBILE_MONEY));
        assertFalse(service.isAvailable(PaymentMethod.ORANGE_MONEY));
    }

    @Test
    void aMethodNeedsBothAccountNameAndNumber() {
        PaymentInstructionsService service = new PaymentInstructionsService(new ManualPaymentProperties(
                new MethodDetails("TEST NAME", " ", null, null),
                new MethodDetails(null, "TEST-0000", null, null)));

        assertFalse(service.isAvailable(PaymentMethod.MTN_MOBILE_MONEY));
        assertFalse(service.isAvailable(PaymentMethod.ORANGE_MONEY));
    }

    @Test
    void aConfiguredMethodShowsItsTrimmedDetailsInBothLanguages() {
        PaymentInstructionsService service = new PaymentInstructionsService(new ManualPaymentProperties(
                new MethodDetails(" TEST NAME ", " TEST-0000 ", " Texte FR ", "  "),
                EMPTY));

        PaymentInstructionsResponseDto mtn = service.getInstructions().stream()
                .filter(m -> m.paymentMethod() == PaymentMethod.MTN_MOBILE_MONEY)
                .findFirst().orElseThrow();

        assertTrue(mtn.available());
        assertEquals("TEST NAME", mtn.accountName());
        assertEquals("TEST-0000", mtn.accountNumber());
        assertEquals("Texte FR", mtn.instructionsFr());
        assertNull(mtn.instructionsEn());
    }

    @Test
    void requireAvailableThrows503ForAnUnconfiguredMethod() {
        PaymentInstructionsService service =
                new PaymentInstructionsService(new ManualPaymentProperties(EMPTY, EMPTY));

        ServiceUnavailableException exception = assertThrows(ServiceUnavailableException.class,
                () -> service.requireAvailable(PaymentMethod.ORANGE_MONEY));

        assertEquals("Payment by Orange Money is not available yet.", exception.getMessage());
    }

    @Test
    void requireAvailablePassesForAConfiguredMethod() {
        PaymentInstructionsService service = new PaymentInstructionsService(new ManualPaymentProperties(
                new MethodDetails("TEST NAME", "TEST-0000", null, null), EMPTY));

        assertDoesNotThrow(() -> service.requireAvailable(PaymentMethod.MTN_MOBILE_MONEY));
    }
}
