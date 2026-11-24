package MbemX2.example.JobForMe.Dto.OTP;



import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Response returned after an OTP sending request.")
public record OtpSendResponseDto(

        @Schema(
                description = "Indicates whether the OTP request was successful.",
                example = "true"
        )
        Boolean success,

        @Schema(
                description = "Message explaining the result of the OTP request.",
                example = "OTP sent successfully."
        )
        String message,

        @Schema(
                description = "Date and time when the user can request another OTP."
        )
        LocalDateTime resendAvailableAt,

        @Schema(
                description = "Date and time when the current OTP expires."
        )
        LocalDateTime expiresAt

) {
}