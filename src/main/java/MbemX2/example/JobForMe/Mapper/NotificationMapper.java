package MbemX2.example.JobForMe.Mapper;



import MbemX2.example.JobForMe.Dto.Notification.NotificationResponseDto;
import MbemX2.example.JobForMe.Entity.Notification;

public class NotificationMapper {

    private NotificationMapper() {
    }

    public static NotificationResponseDto toResponseDto(
            Notification notification) {

        if (notification == null) {
            return null;
        }

        return new NotificationResponseDto(
                notification.getId(),
                notification.getNotificationType(),
                notification.getNotificationChannel(),
                notification.getMessage(),
                notification.getRead(),
                notification.getCreatedAt(),
                notification.getReadAt()
        );
    }
}

