
package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Dto.Notification.NotificationResponseDto;
import MbemX2.example.JobForMe.Entity.Notification;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.NotificationRepository;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.enums.NotificationChannel;
import MbemX2.example.JobForMe.enums.NotificationType;

import jakarta.persistence.EntityNotFoundException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private NotificationService notificationService;

    private User user;
    private Notification notification;

    private final Long userId = 1L;
    private final Long notificationId = 10L;

    @BeforeEach
    void setUp() {

        user = mock(User.class);

        // Only ownership checks need this stub.
        lenient().when(user.getId()).thenReturn(userId);

        notification = Notification.create(
                user,
                NotificationType.GENERAL,
                NotificationChannel.IN_APP,
                "Your notification message."
        );

        ReflectionTestUtils.setField(notification, "id", notificationId);

        // Some tests deliberately simulate a missing user.
        lenient().when(userRepository.findById(userId))
                .thenReturn(Optional.of(user));
    }

    // --------------------------------------------------
    // CREATE NOTIFICATION
    // --------------------------------------------------

    @Test
    void createNotificationShouldCreateAndReturnNotification() {

        when(notificationRepository.save(any(Notification.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        NotificationResponseDto result =
                notificationService.createNotification(
                        userId,
                        NotificationType.NEW_APPLICATION,
                        "You have received a new application."
                );

        assertNotNull(result);
        assertEquals(NotificationType.NEW_APPLICATION, result.notificationType());
        assertEquals(NotificationChannel.IN_APP, result.notificationChannel());
        assertEquals("You have received a new application.", result.message());
        assertFalse(result.read());

        verify(userRepository).findById(userId);
        verify(notificationRepository).save(any(Notification.class));
    }

    @Test
    void createNotificationShouldThrowWhenUserDoesNotExist() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> notificationService.createNotification(
                        userId,
                        NotificationType.GENERAL,
                        "Test notification"
                )
        );

        verify(notificationRepository, never()).save(any());
    }

    // --------------------------------------------------
    // GET USER NOTIFICATIONS
    // --------------------------------------------------

    @Test
    void getUserNotificationsShouldReturnNotifications() {

        when(notificationRepository.findByUserOrderByCreatedAtDesc(user))
                .thenReturn(List.of(notification));

        List<NotificationResponseDto> result =
                notificationService.getUserNotifications(userId);

        assertEquals(1, result.size());
        assertEquals(notificationId, result.get(0).id());
        assertEquals("Your notification message.", result.get(0).message());

        verify(notificationRepository)
                .findByUserOrderByCreatedAtDesc(user);
    }

    @Test
    void getUserNotificationsShouldReturnEmptyListWhenNoNotificationsExist() {

        when(notificationRepository.findByUserOrderByCreatedAtDesc(user))
                .thenReturn(List.of());

        List<NotificationResponseDto> result =
                notificationService.getUserNotifications(userId);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void getUserNotificationsShouldThrowWhenUserDoesNotExist() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> notificationService.getUserNotifications(userId)
        );
    }

    // --------------------------------------------------
    // GET UNREAD NOTIFICATIONS
    // --------------------------------------------------

    @Test
    void getUnreadNotificationsShouldReturnUnreadNotifications() {

        when(notificationRepository
                .findByUserAndReadFalseOrderByCreatedAtDesc(user))
                .thenReturn(List.of(notification));

        List<NotificationResponseDto> result =
                notificationService.getUnreadNotifications(userId);

        assertEquals(1, result.size());
        assertFalse(result.get(0).read());

        verify(notificationRepository)
                .findByUserAndReadFalseOrderByCreatedAtDesc(user);
    }

    @Test
    void getUnreadNotificationsShouldReturnEmptyListWhenNoneExist() {

        when(notificationRepository
                .findByUserAndReadFalseOrderByCreatedAtDesc(user))
                .thenReturn(List.of());

        List<NotificationResponseDto> result =
                notificationService.getUnreadNotifications(userId);

        assertTrue(result.isEmpty());
    }

    @Test
    void getUnreadNotificationsShouldThrowWhenUserDoesNotExist() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> notificationService.getUnreadNotifications(userId)
        );
    }

    // --------------------------------------------------
    // COUNT UNREAD NOTIFICATIONS
    // --------------------------------------------------

    @Test
    void countUnreadNotificationsShouldReturnCount() {

        when(notificationRepository.countByUserAndReadFalse(user))
                .thenReturn(5L);

        long result = notificationService.countUnreadNotifications(userId);

        assertEquals(5L, result);

        verify(notificationRepository).countByUserAndReadFalse(user);
    }

    @Test
    void countUnreadNotificationsShouldReturnZeroWhenNoneExist() {

        when(notificationRepository.countByUserAndReadFalse(user))
                .thenReturn(0L);

        long result = notificationService.countUnreadNotifications(userId);

        assertEquals(0L, result);
    }

    @Test
    void countUnreadNotificationsShouldThrowWhenUserDoesNotExist() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> notificationService.countUnreadNotifications(userId)
        );
    }

    // --------------------------------------------------
    // MARK ONE NOTIFICATION AS READ
    // --------------------------------------------------

    @Test
    void markAsReadShouldMarkNotificationAsRead() {

        when(notificationRepository.findById(notificationId))
                .thenReturn(Optional.of(notification));

        when(notificationRepository.save(notification))
                .thenReturn(notification);

        NotificationResponseDto result =
                notificationService.markAsRead(userId, notificationId);

        assertNotNull(result);
        assertTrue(result.read());
        assertNotNull(result.readAt());

        verify(notificationRepository).save(notification);
    }

    @Test
    void markAsReadShouldThrowWhenNotificationDoesNotExist() {

        when(notificationRepository.findById(notificationId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> notificationService.markAsRead(userId, notificationId)
        );

        verify(notificationRepository, never()).save(any());
    }

    @Test
    void markAsReadShouldRejectAnotherUsersNotification() {

        User anotherUser = mock(User.class);
        when(anotherUser.getId()).thenReturn(2L);

        Notification anotherUsersNotification = Notification.create(
                anotherUser,
                NotificationType.GENERAL,
                NotificationChannel.IN_APP,
                "Another user's notification."
        );

        when(notificationRepository.findById(notificationId))
                .thenReturn(Optional.of(anotherUsersNotification));

        // Ownership: returned as HTTP 403.
        assertThrows(
                MbemX2.example.JobForMe.exception.OperationForbiddenException.class,
                () -> notificationService.markAsRead(userId, notificationId)
        );

        verify(notificationRepository, never()).save(any());
    }

    @Test
    void markAsReadShouldThrowWhenUserDoesNotExist() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> notificationService.markAsRead(userId, notificationId)
        );

        verify(notificationRepository, never()).findById(any());
    }

    // --------------------------------------------------
    // MARK ALL NOTIFICATIONS AS READ
    // --------------------------------------------------

    @Test
    void markAllAsReadShouldMarkAllUnreadNotifications() {

        Notification secondNotification = Notification.create(
                user,
                NotificationType.PAYMENT_SUCCESSFUL,
                NotificationChannel.IN_APP,
                "Your payment was successful."
        );

        List<Notification> notifications =
                List.of(notification, secondNotification);

        when(notificationRepository
                .findByUserAndReadFalseOrderByCreatedAtDesc(user))
                .thenReturn(notifications);

        notificationService.markAllAsRead(userId);

        assertTrue(notification.getRead());
        assertTrue(secondNotification.getRead());

        assertNotNull(notification.getReadAt());
        assertNotNull(secondNotification.getReadAt());

        verify(notificationRepository).saveAll(notifications);
    }

    @Test
    void markAllAsReadShouldSaveEmptyListWhenNoUnreadNotificationsExist() {

        when(notificationRepository
                .findByUserAndReadFalseOrderByCreatedAtDesc(user))
                .thenReturn(List.of());

        notificationService.markAllAsRead(userId);

        verify(notificationRepository).saveAll(List.of());
    }

    @Test
    void markAllAsReadShouldThrowWhenUserDoesNotExist() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> notificationService.markAllAsRead(userId)
        );

        verify(notificationRepository, never()).saveAll(any());
    }

    // --------------------------------------------------
    // DELETE NOTIFICATION
    // --------------------------------------------------

    @Test
    void deleteNotificationShouldDeleteOwnNotification() {

        when(notificationRepository.findById(notificationId))
                .thenReturn(Optional.of(notification));

        notificationService.deleteNotification(userId, notificationId);

        verify(notificationRepository).delete(notification);
    }

    @Test
    void deleteNotificationShouldThrowWhenNotificationDoesNotExist() {

        when(notificationRepository.findById(notificationId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> notificationService.deleteNotification(userId, notificationId)
        );

        verify(notificationRepository, never()).delete(any());
    }

    @Test
    void deleteNotificationShouldRejectAnotherUsersNotification() {

        User anotherUser = mock(User.class);
        when(anotherUser.getId()).thenReturn(2L);

        Notification anotherUsersNotification = Notification.create(
                anotherUser,
                NotificationType.GENERAL,
                NotificationChannel.IN_APP,
                "Another user's notification."
        );

        when(notificationRepository.findById(notificationId))
                .thenReturn(Optional.of(anotherUsersNotification));

        // Ownership: returned as HTTP 403.
        assertThrows(
                MbemX2.example.JobForMe.exception.OperationForbiddenException.class,
                () -> notificationService.deleteNotification(userId, notificationId)
        );

        verify(notificationRepository, never()).delete(any());
    }

    @Test
    void deleteNotificationShouldThrowWhenUserDoesNotExist() {

        when(userRepository.findById(userId))
                .thenReturn(Optional.empty());

        assertThrows(
                EntityNotFoundException.class,
                () -> notificationService.deleteNotification(userId, notificationId)
        );

        verify(notificationRepository, never()).findById(any());
    }
}
