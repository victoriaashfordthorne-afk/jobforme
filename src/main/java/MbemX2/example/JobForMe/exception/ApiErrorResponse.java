package MbemX2.example.JobForMe.exception;




import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.Map;

@Schema(description = "Standard API error response.")
public record ApiErrorResponse(

        @Schema(description = "Date and time when the error occurred.")
        LocalDateTime timestamp,

        @Schema(description = "HTTP status code.", example = "404")
        int status,

        @Schema(description = "HTTP error description.", example = "Not Found")
        String error,

        @Schema(description = "Detailed error message.")
        String message,

        @Schema(description = "API endpoint where the error occurred.",
                example = "/api/jobs/100")
        String path,

        @Schema(description = "Field-specific validation errors.")
        Map<String, String> validationErrors

) {}

