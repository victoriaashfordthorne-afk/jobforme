package MbemX2.example.JobForMe.Service;



import MbemX2.example.JobForMe.Dto.Notification.NotificationResponseDto;
import MbemX2.example.JobForMe.Entity.Notification;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Mapper.NotificationMapper;
import MbemX2.example.JobForMe.Repository.NotificationRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.NotificationChannel;
import MbemX2.example.JobForMe.enums.NotificationType;
import MbemX2.example.JobForMe.exception.OperationForbiddenException;

import jakarta.persistence.EntityNotFoundException;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    // Create an in-app notification
    public NotificationResponseDto createNotification(
            Long userId,
            NotificationType type,
            String message
    ) {

        User user = findUser(userId);

        Notification notification = Notification.create(
                user,
                type,
                NotificationChannel.IN_APP,
                message
        );

        Notification savedNotification =
                notificationRepository.save(notification);

        return NotificationMapper.toResponseDto(savedNotification);
    }

    /**
     * Creates an in-app notification from {@link NotificationMessages}, storing its message key
     * and parameters with the French text. Runs in the caller's transaction, so the notification
     * exists only if the event itself is saved.
     */
    public NotificationResponseDto createNotification(Long userId, NotificationText text) {

        User user = findUser(userId);

        Notification notification = Notification.createWithKey(
                user,
                text.type(),
                NotificationChannel.IN_APP,
                text.message(),
                text.messageKey(),
                NotificationMapper.paramsToJson(text.messageParams())
        );

        return NotificationMapper.toResponseDto(notificationRepository.save(notification));
    }

    // Get all notifications belonging to a user
    @Transactional(readOnly = true)
    public List<NotificationResponseDto> getUserNotifications(Long userId) {

        User user = findUser(userId);

        return notificationRepository
                .findByUserOrderByCreatedAtDesc(user)
                .stream()
                .map(NotificationMapper::toResponseDto)
                .toList();
    }

    // Get unread notifications
    @Transactional(readOnly = true)
    public List<NotificationResponseDto> getUnreadNotifications(Long userId) {

        User user = findUser(userId);

        return notificationRepository
                .findByUserAndReadFalseOrderByCreatedAtDesc(user)
                .stream()
                .map(NotificationMapper::toResponseDto)
                .toList();
    }

    // Count unread notifications
    @Transactional(readOnly = true)
    public long countUnreadNotifications(Long userId) {

        User user = findUser(userId);

        return notificationRepository.countByUserAndReadFalse(user);
    }

    // Mark one notification as read
    public NotificationResponseDto markAsRead(
            Long userId,
            Long notificationId
    ) {

        User user = findUser(userId);

        Notification notification = notificationRepository
                .findById(notificationId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Notification not found.")
                );

        if (!notification.getUser().getId().equals(user.getId())) {
            throw new OperationForbiddenException(
                    "You cannot modify another user's notification."
            );
        }

        notification.markAsRead();

        Notification updatedNotification =
                notificationRepository.save(notification);

        return NotificationMapper.toResponseDto(updatedNotification);
    }

    // Mark all notifications as read
    public void markAllAsRead(Long userId) {

        User user = findUser(userId);

        List<Notification> notifications = notificationRepository
                .findByUserAndReadFalseOrderByCreatedAtDesc(user);

        notifications.forEach(Notification::markAsRead);

        notificationRepository.saveAll(notifications);
    }

    // Delete a notification
    public void deleteNotification(Long userId, Long notificationId) {

        User user = findUser(userId);

        Notification notification = notificationRepository
                .findById(notificationId)
                .orElseThrow(() ->
                        new EntityNotFoundException("Notification not found.")
                );

        if (!notification.getUser().getId().equals(user.getId())) {
            throw new OperationForbiddenException(
                    "You cannot delete another user's notification."
            );
        }

        notificationRepository.delete(notification);
    }

    // Find user
    private User findUser(Long userId) {

        return userRepository.findById(userId)
                .orElseThrow(() ->
                        new EntityNotFoundException("User not found.")
                );
    }
}
