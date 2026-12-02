package MbemX2.example.JobForMe.Service;




import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

@Service
@Primary
@Profile("smspro & !test")
@Slf4j
public class SmsProSmsService implements SmsService {

  private final ObjectMapper objectMapper;
  private final HttpClient httpClient;
  private final String baseUrl;
  private final String apiKey;
  private final String senderId;

  public SmsProSmsService(
    ObjectMapper objectMapper,
    @Value("${app.smspro.base-url}") String baseUrl,
    @Value("${app.smspro.api-key}") String apiKey,
    @Value("${app.smspro.sender-id}") String senderId) {

    this.objectMapper = objectMapper;
    this.baseUrl = baseUrl.replaceAll("/+$", "");
    this.apiKey = apiKey;
    this.senderId = senderId;

    this.httpClient = HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(15))
      .build();
  }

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

    if (apiKey == null || apiKey.isBlank()) {
      throw new IllegalStateException(
        "SMSPro API key is not configured."
      );
    }

    try {
      String requestBody = objectMapper.writeValueAsString(
        Map.of(
          "to", phoneNumber.trim(),
          "message", message,
          "from", senderId
        )
      );

      HttpRequest request = HttpRequest.newBuilder()
        .uri(URI.create(
          baseUrl + "/api/v1/messages"
        ))
        .timeout(Duration.ofSeconds(15))
        .header(
          "Authorization",
          "Bearer " + apiKey
        )
        .header(
          "Content-Type",
          "application/json"
        )
        .POST(HttpRequest.BodyPublishers.ofString(
          requestBody,
          StandardCharsets.UTF_8
        ))
        .build();

      HttpResponse<String> response = httpClient.send(
        request,
        HttpResponse.BodyHandlers.ofString()
      );

      if (response.statusCode() != 201) {
        throw new IllegalStateException(
          "SMSPro rejected the SMS. HTTP status: "
            + response.statusCode()
            + ". "
            + extractErrorMessage(response.body())
        );
      }

      JsonNode responseJson =
        objectMapper.readTree(response.body());

      String messageId = responseJson.path("message_id")
        .asText("unknown");

      boolean testMode = responseJson.path("test")
        .asBoolean(false);

      log.info(
        "SMSPro accepted SMS. Message ID: {}. Test mode: {}",
        messageId,
        testMode
      );

    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();

      throw new IllegalStateException(
        "SMSPro request was interrupted.",
        exception
      );

    } catch (IOException exception) {
      throw new IllegalStateException(
        "Could not communicate with SMSPro.",
        exception
      );
    }
  }

  private String extractErrorMessage(String responseBody) {

    try {
      JsonNode json = objectMapper.readTree(responseBody);

      return json.path("message")
        .asText("No additional error information.");

    } catch (Exception exception) {
      return "No additional error information.";
    }
  }
}
