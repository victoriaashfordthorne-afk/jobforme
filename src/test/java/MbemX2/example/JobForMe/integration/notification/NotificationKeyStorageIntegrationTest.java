package MbemX2.example.JobForMe.integration.notification;

import MbemX2.example.JobForMe.Dto.Notification.NotificationResponseDto;
import MbemX2.example.JobForMe.Entity.User;
import MbemX2.example.JobForMe.Repository.UserRepository;
import MbemX2.example.JobForMe.Service.NotificationMessages;
import MbemX2.example.JobForMe.Service.NotificationService;
import MbemX2.example.JobForMe.enums.NotificationType;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Step 6: notifications keep their message key and parameters in the database. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class NotificationKeyStorageIntegrationTest {

    @Autowired private NotificationService notificationService;
    @Autowired private UserRepository userRepository;

    @Test
    void keyAndParametersAreStoredAndReturned() {
        User user = userRepository.save(User.createCustomer("Key User", "+237690600001", "key.user@example.com"));

        notificationService.createNotification(user.getId(),
                NotificationMessages.accountSuspended("Spam répété", null));

        List<NotificationResponseDto> notifications = notificationService.getUserNotifications(user.getId());

        assertEquals(1, notifications.size());
        NotificationResponseDto stored = notifications.get(0);
        assertEquals(NotificationType.ACCOUNT_SUSPENDED, stored.notificationType());
        assertEquals("account.suspended", stored.messageKey());
        assertEquals(Map.of("reason", "Spam répété"), stored.messageParams());
        assertEquals("Votre compte a été suspendu. Motif : Spam répété", stored.message());
    }

    @Test
    void olderNotificationsWithoutAKeyStillWork() {
        User user = userRepository.save(User.createCustomer("Old User", "+237690600002", "old.user@example.com"));

        notificationService.createNotification(user.getId(), NotificationType.GENERAL, "Ancien message.");

        NotificationResponseDto stored = notificationService.getUserNotifications(user.getId()).get(0);
        assertNull(stored.messageKey());
        assertEquals(Map.of(), stored.messageParams());
        assertEquals("Ancien message.", stored.message());
    }
}
