
package MbemX2.example.JobForMe.Service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@Profile("dev & !prod")
public class DevelopmentSmsService implements SmsService {

    @Override
    public void sendSms(String phoneNumber, String message) {

        if (phoneNumber == null || phoneNumber.isBlank()) {
            throw new IllegalArgumentException(
                    "Phone number is required."
            );
        }

        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException(
                    "SMS message cannot be empty."
            );
        }

        log.warn("========== DEVELOPMENT SMS ==========");
        log.warn("Phone number: {}", phoneNumber);
        log.warn("Message: {}", message);
        log.warn("This is a development-only SMS service.");
        log.warn("=====================================");
    }
}
