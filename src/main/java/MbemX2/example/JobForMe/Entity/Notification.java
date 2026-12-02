
package MbemX2.example.JobForMe.Entity;

import MbemX2.example.JobForMe.enums.NotificationChannel;
import MbemX2.example.JobForMe.enums.NotificationType;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "notifications")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Schema(description = "Stores notifications sent to JobForMe users.")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type", nullable = false, length = 40)
    private NotificationType notificationType;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_channel", nullable = false, length = 20)
    private NotificationChannel notificationChannel;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(name = "is_read", nullable = false)
    private Boolean read = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "read_at")
    private LocalDateTime readAt;

    /** Stable key of the text, e.g. "payment.confirmed" (null for notifications created before step 6). */
    @Column(name = "message_key", length = 100)
    private String messageKey;

    /** Parameters of the text as a JSON object of strings (null when there is no key). */
    @Column(name = "message_params", length = 2000)
    private String messageParams;

    /** A notification whose text can be translated later from its key and parameters. */
    public static Notification createWithKey(
            User user,
            NotificationType notificationType,
            NotificationChannel notificationChannel,
            String message,
            String messageKey,
            String messageParamsJson
    ) {
        Notification notification = create(user, notificationType, notificationChannel, message);

        if (messageKey == null || messageKey.isBlank() || messageKey.length() > 100) {
            throw new IllegalArgumentException("A message key of at most 100 characters is required.");
        }

        if (messageParamsJson != null && messageParamsJson.length() > 2000) {
            throw new IllegalArgumentException("Message parameters cannot exceed 2000 characters.");
        }

        notification.messageKey = messageKey;
        notification.messageParams = messageParamsJson;

        return notification;
    }

    // Factory method
    public static Notification create(
            User user,
            NotificationType notificationType,
            NotificationChannel notificationChannel,
            String message
    ) {

        if (user == null) {
            throw new IllegalArgumentException("User is required.");
        }

        if (notificationType == null) {
            throw new IllegalArgumentException("Notification type is required.");
        }

        if (notificationChannel == null) {
            throw new IllegalArgumentException("Notification channel is required.");
        }

        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Notification message is required.");
        }

        if (message.length() > 500) {
            throw new IllegalArgumentException("Message cannot exceed 500 characters.");
        }

        Notification notification = new Notification();

        notification.user = user;
        notification.notificationType = notificationType;
        notification.notificationChannel = notificationChannel;
        notification.message = message.trim();
        notification.read = false;

        return notification;
    }

    // Mark notification as read
    public void markAsRead() {

        if (Boolean.TRUE.equals(this.read)) {
            return;
        }

        this.read = true;
        this.readAt = LocalDateTime.now();
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
