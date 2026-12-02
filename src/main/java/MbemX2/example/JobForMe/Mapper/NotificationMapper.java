package MbemX2.example.JobForMe.Mapper;

import MbemX2.example.JobForMe.Dto.Notification.NotificationResponseDto;
import MbemX2.example.JobForMe.Entity.Notification;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Map;

public class NotificationMapper {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final TypeReference<Map<String, String>> PARAMS = new TypeReference<>() {
    };

    private NotificationMapper() {
    }

    public static NotificationResponseDto toResponseDto(
            Notification notification) {

        if (notification == null) {
            return null;
        }

        return new NotificationResponseDto(
                notification.getId(),
                notification.getNotificationType(),
                notification.getNotificationChannel(),
                notification.getMessage(),
                notification.getRead(),
                notification.getCreatedAt(),
                notification.getReadAt(),
                notification.getMessageKey(),
                paramsFromJson(notification.getMessageParams())
        );
    }

    /** The parameters as a JSON object, or null when there are none. */
    public static String paramsToJson(Map<String, String> params) {

        if (params == null || params.isEmpty()) {
            return null;
        }

        try {
            return JSON.writeValueAsString(params);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Notification parameters cannot be stored.", e);
        }
    }

    /** The stored parameters, or an empty map when there are none or they cannot be read. */
    public static Map<String, String> paramsFromJson(String json) {

        if (json == null || json.isBlank()) {
            return Map.of();
        }

        try {
            return JSON.readValue(json, PARAMS);
        } catch (JsonProcessingException e) {
            return Map.of();
        }
    }
}
