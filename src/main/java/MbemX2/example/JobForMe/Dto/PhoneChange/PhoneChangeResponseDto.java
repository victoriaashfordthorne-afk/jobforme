package MbemX2.example.JobForMe.Dto.PhoneChange;



import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Response containing information about a phone number change request.")
public record PhoneChangeResponseDto(

        @Schema(description = "Unique identifier of the phone change request.", example = "1")
        Long id,

        @Schema(description = "Previous phone number.", example = "+237690123456")
        String oldPhoneNumber,

        @Schema(description = "Requested new phone number.", example = "+237680987654")
        String newPhoneNumber,

        @Schema(description = "Indicates whether the new phone number has been verified.", example = "true")
        Boolean newPhoneVerified,

        @Schema(description = "Current status of the phone change request.", example = "PENDING")
        String status,

        @Schema(description = "Administrator's response to the request.")
        String adminResponse,

        @Schema(description = "Date and time when the request was created.")
        LocalDateTime createdAt,

        @Schema(description = "Date and time when the request was reviewed.")
        LocalDateTime reviewedAt

) {
}
