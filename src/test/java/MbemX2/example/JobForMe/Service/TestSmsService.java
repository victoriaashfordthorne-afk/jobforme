package MbemX2.example.JobForMe.Service;



import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
@Primary
@Profile("test")
public class TestSmsService implements SmsService {

    private final List<String> sentMessages =
            Collections.synchronizedList(new ArrayList<>());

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

        sentMessages.add(phoneNumber + " | " + message);
    }

    public List<String> getSentMessages() {
        return List.copyOf(sentMessages);
    }

    public void clearMessages() {
        sentMessages.clear();
    }
}

