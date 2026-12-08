package MbemX2.example.JobForMe.Service;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Sends text messages through Twilio's Programmable Messaging API
 * (POST /2010-04-01/Accounts/{AccountSid}/Messages.json, HTTP Basic authentication).
 *
 * <p>Created only when TWILIO_ACCOUNT_SID, TWILIO_AUTH_TOKEN and TWILIO_FROM_NUMBER are all set
 * (see SmsProviderConfig). Follows the SmsService contract: it returns only when Twilio has
 * accepted the message (HTTP 201) and throws otherwise, so the caller answers 503 and stores no
 * code. The verification code itself is never logged.</p>
 */
@Slf4j
public class TwilioSmsService implements SmsService {

    private final HttpClient httpClient;
    private final String baseUrl;
    private final String accountSid;
    private final String authToken;
    private final String fromNumber;

    public TwilioSmsService(String baseUrl, String accountSid, String authToken, String fromNumber) {
        this(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(),
                baseUrl, accountSid, authToken, fromNumber);
    }

    TwilioSmsService(HttpClient httpClient, String baseUrl, String accountSid, String authToken, String fromNumber) {
        this.httpClient = httpClient;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.accountSid = accountSid.trim();
        this.authToken = authToken.trim();
        this.fromNumber = fromNumber.trim();
    }

    @Override
    public void sendSms(String phoneNumber, String message) {

        if (phoneNumber == null || phoneNumber.isBlank()) {
            throw new IllegalArgumentException("Phone number is required.");
        }

        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("SMS message cannot be empty.");
        }

        Map<String, String> form = new LinkedHashMap<>();
        form.put("To", phoneNumber.trim());
        form.put("From", fromNumber);
        form.put("Body", message);

        String body = form.entrySet().stream()
                .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "="
                        + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));

        String credentials = Base64.getEncoder()
                .encodeToString((accountSid + ":" + authToken).getBytes(StandardCharsets.UTF_8));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/2010-04-01/Accounts/" + accountSid + "/Messages.json"))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Basic " + credentials)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("The SMS request to Twilio was interrupted.", e);
        } catch (IOException e) {
            throw new IllegalStateException("Could not reach Twilio.", e);
        }

        if (response.statusCode() != 201) {
            // Twilio's error body explains the cause (e.g. code 21608: unverified number on a trial account).
            throw new IllegalStateException("Twilio refused the SMS (HTTP " + response.statusCode() + "): "
                    + abbreviate(response.body()));
        }

        log.info("SMS accepted by Twilio for {}.", maskPhone(phoneNumber));
    }

    private static String abbreviate(String text) {
        if (text == null) {
            return "";
        }
        String oneLine = text.replaceAll("\\s+", " ");
        return oneLine.length() <= 300 ? oneLine : oneLine.substring(0, 300) + "…";
    }

    static String maskPhone(String phone) {
        String value = phone.trim();
        return value.length() <= 4 ? "****" : "****" + value.substring(value.length() - 4);
    }
}
