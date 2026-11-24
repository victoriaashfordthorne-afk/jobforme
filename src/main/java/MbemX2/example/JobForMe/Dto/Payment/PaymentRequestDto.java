package MbemX2.example.JobForMe.Dto.Payment;


import MbemX2.example.JobForMe.enums.PaymentMethod;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

@Schema(description = "Request payload used to initiate a credit purchase.")
public record PaymentRequestDto(

        @NotNull(message = "Payment method is required.")
        @Schema(
                description = "Mobile money payment method.",
                example = "MTN_MOBILE_MONEY",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        PaymentMethod paymentMethod,

        @NotBlank(message = "Payment phone number is required.")
        @Pattern(
                regexp = "^\\+[1-9]\\d{7,14}$",
                message = "Enter a valid international phone number."
        )
        @Schema(
                description = "Phone number used for the mobile money payment.",
                example = "+237690123456",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String paymentPhoneNumber,

        @NotNull(message = "Credit package ID is required.")
        @Schema(
                description = "ID of the credit package selected by the provider.",
                example = "1",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        Long creditPackageId

) {
}
