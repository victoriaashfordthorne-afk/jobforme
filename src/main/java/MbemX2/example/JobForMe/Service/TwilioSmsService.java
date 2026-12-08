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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Sends text messages through Twilio's Programmable Messaging API
 * (POST /2010-04-01/Accounts/{AccountSid}/Messages.json, HTTP Basic authentication).
 *
 * <p>Created only when TWILIO_ACCOUNT_SID, TWILIO_AUTH_TOKEN and TWILIO_FROM_NUMBER are all set
 * (see SmsProviderConfig). Follows the SmsService contract: it returns only when Twilio has
 * accepted the message (HTTP 201) and throws otherwise, so the caller answers 503 and stores no
 * code. Never logged: the verification code, the full phone number (only its last 4 digits), the
 * credentials, or Twilio's response text (only its numeric error code).</p>
 */
@Slf4j
public class TwilioSmsService implements SmsService {

    /** Twilio's numeric error code in its JSON error response, e.g. "code": 21608 (at most 6 digits). */
    private static final Pattern TWILIO_ERROR_CODE = Pattern.compile("\"code\"\\s*:\\s*(\\d{1,6})\\b");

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
            throw new IllegalStateException(describeRefusal(response.statusCode(), response.body()));
        }

        log.info("SMS accepted by Twilio for {}.", maskPhone(phoneNumber));
    }

    /**
     * A refusal description that is safe to log. Twilio's response text can contain the recipient's
     * phone number and other request details, so it is never included: only the HTTP status and
     * Twilio's numeric error code, which identifies the cause (e.g. 21608: unverified number on a
     * trial account; 21408: country not enabled; 20003: wrong credentials).
     */
    static String describeRefusal(int httpStatus, String responseBody) {
        String code = null;
        if (responseBody != null) {
            Matcher matcher = TWILIO_ERROR_CODE.matcher(responseBody);
            if (matcher.find()) {
                code = matcher.group(1);
            }
        }
        return code == null
                ? "Twilio refused the SMS (HTTP " + httpStatus + ")."
                : "Twilio refused the SMS (HTTP " + httpStatus + ", Twilio error " + code
                        + ", see https://www.twilio.com/docs/errors/" + code + ").";
    }

    static String maskPhone(String phone) {
        String value = phone.trim();
        return value.length() <= 4 ? "****" : "****" + value.substring(value.length() - 4);
    }
}
