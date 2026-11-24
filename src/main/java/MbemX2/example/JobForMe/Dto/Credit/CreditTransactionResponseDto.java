package MbemX2.example.JobForMe.Dto.Credit;



import MbemX2.example.JobForMe.enums.TransactionType;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Response containing information about a provider's credit transaction.")
public record CreditTransactionResponseDto(

        @Schema(description = "Unique identifier of the transaction.", example = "1")
        Long id,

        @Schema(description = "Type of credit transaction.", example = "CREDIT_PURCHASE")
        TransactionType transactionType,

        @Schema(description = "Number of credits added or deducted.", example = "-1")
        Integer creditAmount,

        @Schema(description = "Provider's credit balance after this transaction.", example = "9")
        Integer balanceAfter,

        @Schema(description = "Description of the transaction.")
        String description,

        @Schema(description = "Date and time when the transaction occurred.")
        LocalDateTime createdAt

) {
}
