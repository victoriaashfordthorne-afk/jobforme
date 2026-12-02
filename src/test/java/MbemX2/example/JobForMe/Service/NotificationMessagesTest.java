package MbemX2.example.JobForMe.Service;

import MbemX2.example.JobForMe.Entity.Payment;
import MbemX2.example.JobForMe.enums.NotificationType;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NotificationMessagesTest {

    @Test
    void everyKeyExistsInFrenchAndEnglish() {
        assertEquals(NotificationMessages.keys(Locale.FRENCH), NotificationMessages.keys(Locale.ENGLISH));
        assertFalse(NotificationMessages.keys(Locale.FRENCH).isEmpty());
    }

    @Test
    void everyPlaceholderIsFilledInBothLanguages() {
        Map<String, String> params = Map.ofEntries(
                Map.entry("provider", "P"), Map.entry("job", "J"), Map.entry("credits", "1"),
                Map.entry("actor", "A"), Map.entry("reason", "R"), Map.entry("reference", "JF-1"),
                Map.entry("amount", "5000"), Map.entry("currency", "XAF"), Map.entry("payoutId", "OP-1"),
                Map.entry("balance", "0"), Map.entry("until", "01/01/2027 10:00"));

        for (Locale locale : new Locale[]{Locale.FRENCH, Locale.ENGLISH}) {
            for (String key : NotificationMessages.keys(locale)) {
                String text = NotificationMessages.render(key, params, locale);
                assertFalse(text.contains("{"), key + " (" + locale + ") has an unfilled placeholder: " + text);
            }
        }
    }

    @Test
    void aTextStoresItsKeyParametersAndFrenchMessage() {
        Payment payment = mock(Payment.class);
        when(payment.getTransactionReference()).thenReturn("JF-ABCD2345");
        when(payment.getCreditsToReceive()).thenReturn(10);

        NotificationText text = NotificationMessages.paymentConfirmed(payment);

        assertEquals(NotificationType.PAYMENT_SUCCESSFUL, text.type());
        assertEquals("payment.confirmed", text.messageKey());
        assertEquals(Map.of("reference", "JF-ABCD2345", "credits", "10"), text.messageParams());
        assertEquals("Votre paiement JF-ABCD2345 a été confirmé. 10 crédit(s) ont été ajoutés à votre solde.",
                text.message());
        assertEquals("Your payment JF-ABCD2345 was confirmed. 10 credit(s) were added to your balance.",
                NotificationMessages.render(text.messageKey(), text.messageParams(), Locale.ENGLISH));
    }

    @Test
    void unknownLanguagesFallBackToFrench() {
        assertEquals("Votre compte a été réactivé.",
                NotificationMessages.render(NotificationMessages.ACCOUNT_REACTIVATED, Map.of(), Locale.GERMAN));
    }

    @Test
    void longTextsAreLimitedTo500Characters() {
        NotificationText text = NotificationMessages.accountSuspended("x".repeat(900), null);
        assertEquals(500, text.message().length());
        assertTrue(text.message().endsWith("…"));
    }

    @Test
    void suspensionWithAnEndDateUsesTheDatedText() {
        NotificationText text = NotificationMessages.accountSuspended("Fraude", LocalDateTime.of(2027, 1, 2, 9, 30));
        assertEquals(NotificationMessages.ACCOUNT_SUSPENDED_UNTIL, text.messageKey());
        assertEquals("Votre compte a été suspendu jusqu’au 02/01/2027 09:30. Motif : Fraude", text.message());
    }

    @Test
    void anUnknownKeyIsRefused() {
        assertThrows(IllegalArgumentException.class,
                () -> NotificationMessages.render("nope", Map.of(), Locale.FRENCH));
    }
}
