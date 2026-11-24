package MbemX2.example.JobForMe.Dto.ApplicationDto;


import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Request payload used by a customer to accept or reject a job application.")
public record JobApplicationDecisionRequestDto(

        @NotNull(message = "Application decision is required.")
        @Schema(
                description = "Indicates whether the application is accepted.",
                example = "true"
        )
        Boolean accepted,

        @Size(max = 500, message = "Response cannot exceed 500 characters.")
        @Schema(
                description = "Optional message explaining the customer's decision."
        )
        String response

) {
}
