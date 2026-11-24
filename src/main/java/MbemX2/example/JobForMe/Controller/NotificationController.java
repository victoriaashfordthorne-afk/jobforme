package MbemX2.example.JobForMe.Controller;




import MbemX2.example.JobForMe.Dto.Notification.NotificationResponseDto;
import MbemX2.example.JobForMe.Security.UserPrincipal;
import MbemX2.example.JobForMe.Service.NotificationService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
@Tag(
        name = "Notifications",
        description = "Endpoints for managing user notifications."
)
public class NotificationController {

    private final NotificationService notificationService;

    // Get all notifications belonging to the authenticated user
    @GetMapping("/me")
    @Operation(
            summary = "Get my notifications",
            description = "Returns all notifications belonging to the authenticated user, ordered from newest to oldest."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Notifications retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "404", description = "User not found.")
    })
    public ResponseEntity<List<NotificationResponseDto>> getMyNotifications(
            @AuthenticationPrincipal UserPrincipal principal
    ) {

        return ResponseEntity.ok(
                notificationService.getUserNotifications(principal.getUserId())
        );
    }

    // Get unread notifications
    @GetMapping("/me/unread")
    @Operation(
            summary = "Get my unread notifications",
            description = "Returns only unread notifications belonging to the authenticated user."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Unread notifications retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "404", description = "User not found.")
    })
    public ResponseEntity<List<NotificationResponseDto>> getMyUnreadNotifications(
            @AuthenticationPrincipal UserPrincipal principal
    ) {

        return ResponseEntity.ok(
                notificationService.getUnreadNotifications(principal.getUserId())
        );
    }

    // Count unread notifications
    @GetMapping("/me/unread/count")
    @Operation(
            summary = "Count my unread notifications",
            description = "Returns the number of unread notifications belonging to the authenticated user."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Unread notification count retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required.")
    })
    public ResponseEntity<Long> countMyUnreadNotifications(
            @AuthenticationPrincipal UserPrincipal principal
    ) {

        return ResponseEntity.ok(
                notificationService.countUnreadNotifications(principal.getUserId())
        );
    }

    // Mark one notification as read
    @PatchMapping("/{notificationId}/read")
    @Operation(
            summary = "Mark a notification as read",
            description = "Marks one notification belonging to the authenticated user as read."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Notification marked as read."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "404", description = "Notification not found."),
            @ApiResponse(responseCode = "403", description = "Notification belongs to another user.")
    })
    public ResponseEntity<NotificationResponseDto> markAsRead(
            @Parameter(description = "Notification identifier.", example = "1")
            @PathVariable Long notificationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {

        return ResponseEntity.ok(
                notificationService.markAsRead(
                        principal.getUserId(),
                        notificationId
                )
        );
    }

    // Mark all notifications as read
    @PatchMapping("/me/read-all")
    @Operation(
            summary = "Mark all notifications as read",
            description = "Marks every unread notification belonging to the authenticated user as read."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "All notifications marked as read."),
            @ApiResponse(responseCode = "401", description = "Authentication required.")
    })
    public ResponseEntity<Void> markAllAsRead(
            @AuthenticationPrincipal UserPrincipal principal
    ) {

        notificationService.markAllAsRead(principal.getUserId());

        return ResponseEntity.noContent().build();
    }

    // Delete one notification
    @DeleteMapping("/{notificationId}")
    @Operation(
            summary = "Delete a notification",
            description = "Deletes a notification belonging to the authenticated user."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Notification deleted successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Notification belongs to another user."),
            @ApiResponse(responseCode = "404", description = "Notification not found.")
    })
    public ResponseEntity<Void> deleteNotification(
            @Parameter(description = "Notification identifier.", example = "1")
            @PathVariable Long notificationId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {

        notificationService.deleteNotification(
                principal.getUserId(),
                notificationId
        );

        return ResponseEntity.noContent().build();
    }
}

