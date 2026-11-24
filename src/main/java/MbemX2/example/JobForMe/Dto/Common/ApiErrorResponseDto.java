package MbemX2.example.JobForMe.Dto.Common;



import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.Map;

@Schema(description = "Standard API error response.")
public record ApiErrorResponseDto(

        @Schema(description = "HTTP status code.", example = "400")
        int status,

        @Schema(description = "Short error description.", example = "Bad Request")
        String error,

        @Schema(description = "Detailed error message.")
        String message,

        @Schema(description = "API endpoint where the error occurred.", example = "/api/users")
        String path,

        @Schema(description = "Date and time when the error occurred.")
        LocalDateTime timestamp,

        @Schema(description = "Field-specific validation errors, if any.")
        Map<String, String> validationErrors

) {
}