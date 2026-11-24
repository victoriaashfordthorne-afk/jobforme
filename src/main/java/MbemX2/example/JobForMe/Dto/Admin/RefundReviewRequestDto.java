package MbemX2.example.JobForMe.Dto.Admin;


import MbemX2.example.JobForMe.enums.RefundStatus;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Request payload used by an administrator to review a refund request.")
public record RefundReviewRequestDto(

        @NotNull(message = "Refund decision is required.")
        @Schema(
                description = "Administrator's decision on the refund request.",
                example = "APPROVED"
        )
        RefundStatus decision,

        @Size(max = 500, message = "Admin response cannot exceed 500 characters.")
        @Schema(
                description = "Optional explanation of the administrator's decision.",
                example = "Refund approved after reviewing the payment."
        )
        String adminResponse

) {
}