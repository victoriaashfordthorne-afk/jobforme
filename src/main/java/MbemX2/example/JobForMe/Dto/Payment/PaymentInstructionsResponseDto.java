package MbemX2.example.JobForMe.Dto.Payment;

import MbemX2.example.JobForMe.enums.PaymentMethod;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "How to pay with one Mobile Money method. The details are null while the "
        + "platform has not configured this method; payments with it are then unavailable.")
public record PaymentInstructionsResponseDto(

        @Schema(description = "Payment method.", example = "MTN_MOBILE_MONEY")
        PaymentMethod paymentMethod,

        @Schema(description = "True when the platform has configured this method and payments can be made.",
                example = "false")
        boolean available,

        @Schema(description = "Name of the account to pay. Null while not configured.",
                example = "Set by the platform administrator", nullable = true)
        String accountName,

        @Schema(description = "Mobile Money number or merchant code to pay. Null while not configured.",
                example = "Set by the platform administrator", nullable = true)
        String accountNumber,

        @Schema(description = "Payment instructions in French. Null while not configured.", nullable = true)
        String instructionsFr,

        @Schema(description = "Payment instructions in English. Null while not configured.", nullable = true)
        String instructionsEn
) {
}
