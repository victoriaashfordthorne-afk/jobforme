package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.enums.NotificationType;

import java.util.Map;

/**
 * One notification, ready to store: its type, a stable message key, the parameters used in the
 * text, and the text itself in French (the platform's default language).
 *
 * <p>Clients can show {@code message} as is, or translate {@code messageKey} with
 * {@code messageParams} (see {@link NotificationMessages#render}).</p>
 */
public record NotificationText(
        NotificationType type,
        String messageKey,
        Map<String, String> messageParams,
        String message
) {
}
