package MbemX2.example.JobForMe.Dto.Admin;


import MbemX2.example.JobForMe.enums.RefundStatus;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Request payload used by an administrator to approve or reject a pending refund request.")
public record RefundReviewRequestDto(

        @NotNull(message = "Refund decision is required.")
        @Schema(
                description = "Administrator's decision: APPROVED or REJECTED. Approval does not send any "
                        + "money and does not change credits.",
                example = "APPROVED",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        RefundStatus decision,

        @NotBlank(message = "A reason for the decision is required.")
        @Size(max = 500, message = "Admin response cannot exceed 500 characters.")
        @Schema(
                description = "Required reason for the decision, shown to the provider.",
                example = "Refund approved after reviewing the payment.",
                requiredMode = Schema.RequiredMode.REQUIRED
        )
        String adminResponse

) {
}