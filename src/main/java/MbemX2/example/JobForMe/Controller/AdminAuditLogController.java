package MbemX2.example.JobForMe.Controller;




import MbemX2.example.JobForMe.Dto.Admin.AdminAuditLogResponseDto;
import MbemX2.example.JobForMe.Security.UserPrincipal;
import MbemX2.example.JobForMe.Service.AdminAuditLogService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/audit-logs")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(
        name = "Admin Audit Logs",
        description = "Endpoints for viewing administrative activity records."
)
public class AdminAuditLogController {

    private final AdminAuditLogService adminAuditLogService;

    @GetMapping
    @Operation(
            summary = "Get all audit logs",
            description = "Retrieves all administrative actions, ordered from newest to oldest. Only administrators can access this endpoint."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Audit logs retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication is required."),
            @ApiResponse(responseCode = "403", description = "Administrator access is required.")
    })
    public ResponseEntity<List<AdminAuditLogResponseDto>> getAllAuditLogs(
            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                adminAuditLogService.getAllAuditLogs(principal.getUserId())
        );
    }

    @GetMapping("/{auditLogId}")
    @Operation(
            summary = "Get an audit log by ID",
            description = "Retrieves the complete details of a specific administrative action."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Audit log retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication is required."),
            @ApiResponse(responseCode = "403", description = "Administrator access is required."),
            @ApiResponse(responseCode = "404", description = "Audit log not found.")
    })
    public ResponseEntity<AdminAuditLogResponseDto> getAuditLogById(
            @Parameter(description = "Unique audit log identifier.", example = "1")
            @PathVariable Long auditLogId,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                adminAuditLogService.getAuditLogDetails(
                        principal.getUserId(),
                        auditLogId
                )
        );
    }

    @GetMapping("/administrators/{targetAdminId}")
    @Operation(
            summary = "Get logs created by an administrator",
            description = "Retrieves all audit logs created by the specified administrator. Only administrators can access this endpoint."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Administrator audit logs retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication is required."),
            @ApiResponse(responseCode = "403", description = "Administrator access is required."),
            @ApiResponse(responseCode = "404", description = "Administrator not found.")
    })
    public ResponseEntity<List<AdminAuditLogResponseDto>> getAuditLogsByAdmin(
            @Parameter(description = "ID of the administrator whose actions should be retrieved.", example = "2")
            @PathVariable Long targetAdminId,

            @AuthenticationPrincipal UserPrincipal principal) {

        return ResponseEntity.ok(
                adminAuditLogService.getAuditLogsByAdmin(
                        principal.getUserId(),
                        targetAdminId
                )
        );
    }
}

