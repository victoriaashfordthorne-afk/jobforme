package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Config.ManualPaymentProperties;
import MbemX2.example.JobForMe.Dto.Payment.PaymentInstructionsResponseDto;
import MbemX2.example.JobForMe.enums.PaymentMethod;
import MbemX2.example.JobForMe.exception.ServiceUnavailableException;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

/**
 * Payment instructions for manual Mobile Money payments, read from configuration only.
 * Nothing is shown and no payment can be started for a method that is not configured.
 */
@Service
@RequiredArgsConstructor
public class PaymentInstructionsService {

    private final ManualPaymentProperties properties;

    public boolean isAvailable(PaymentMethod paymentMethod) {

        ManualPaymentProperties.MethodDetails details = properties.detailsFor(paymentMethod);

        return details != null && details.isConfigured();
    }

    /** Throws 503 when the method has no configured payment details. */
    public void requireAvailable(PaymentMethod paymentMethod) {

        if (!isAvailable(paymentMethod)) {
            throw new ServiceUnavailableException(
                    "Payment by " + label(paymentMethod) + " is not available yet."
            );
        }
    }

    public List<PaymentInstructionsResponseDto> getInstructions() {

        return Arrays.stream(PaymentMethod.values())
                .map(this::instructionsFor)
                .toList();
    }

    private PaymentInstructionsResponseDto instructionsFor(PaymentMethod paymentMethod) {

        if (!isAvailable(paymentMethod)) {
            return new PaymentInstructionsResponseDto(paymentMethod, false, null, null, null, null);
        }

        ManualPaymentProperties.MethodDetails details = properties.detailsFor(paymentMethod);

        return new PaymentInstructionsResponseDto(
                paymentMethod,
                true,
                details.accountName().trim(),
                details.accountNumber().trim(),
                blankToNull(details.instructionsFr()),
                blankToNull(details.instructionsEn())
        );
    }

    private static String label(PaymentMethod paymentMethod) {

        if (paymentMethod == null) {
            return "this method";
        }

        return switch (paymentMethod) {
            case MTN_MOBILE_MONEY -> "MTN Mobile Money";
            case ORANGE_MONEY -> "Orange Money";
        };
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
