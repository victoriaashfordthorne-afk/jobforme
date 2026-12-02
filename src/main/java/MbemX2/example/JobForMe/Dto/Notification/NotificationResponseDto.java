package MbemX2.example.JobForMe.Dto.Notification;



import MbemX2.example.JobForMe.enums.NotificationType;
import MbemX2.example.JobForMe.enums.NotificationChannel;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.Map;

@Schema(description = "Response containing information about a user notification.")
public record NotificationResponseDto(

        @Schema(description = "Unique identifier of the notification.", example = "1")
        Long id,

        @Schema(description = "Type of notification.", example = "NEW_APPLICATION")
        NotificationType notificationType,

        @Schema(description = "Delivery channel used for the notification.", example = "IN_APP")
        NotificationChannel notificationChannel,

        @Schema(description = "Notification message.")
        String message,

        @Schema(description = "Indicates whether the notification has been read.", example = "false")
        Boolean read,

        @Schema(description = "Date and time when the notification was created.")
        LocalDateTime createdAt,

        @Schema(description = "Date and time when the notification was read.")
        LocalDateTime readAt,

        @Schema(description = "Stable key of the message, for translation (null for older notifications).",
                example = "payment.confirmed")
        String messageKey,

        @Schema(description = "Values used in the message, by name (empty for older notifications).",
                example = "{\"reference\":\"JF-AB12CD34\",\"credits\":\"10\"}")
        Map<String, String> messageParams

) {
}
