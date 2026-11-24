package MbemX2.example.JobForMe.Controller;




import MbemX2.example.JobForMe.Dto.Credit.CreditTransactionResponseDto;
import MbemX2.example.JobForMe.Security.UserPrincipal;
import MbemX2.example.JobForMe.Service.CreditService;

import io.swagger.v3.oas.annotations.Operation;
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
@RequestMapping("/api/credits")
@RequiredArgsConstructor
@Tag(
        name = "Credits",
        description = "Endpoints for checking service-provider credit balances and transaction history."
)
@PreAuthorize("hasRole('SERVICE_PROVIDER')")
public class CreditController {

    private final CreditService creditService;

    // Get the authenticated provider's credit balance
    @GetMapping("/me/balance")
    @Operation(
            summary = "Get my credit balance",
            description = "Returns the current credit balance of the authenticated service provider."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Credit balance retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Service-provider access required."),
            @ApiResponse(responseCode = "404", description = "Provider profile not found.")
    })
    public ResponseEntity<Integer> getMyCreditBalance(
            @AuthenticationPrincipal UserPrincipal principal
    ) {

        return ResponseEntity.ok(
                creditService.getCreditBalance(principal.getUserId())
        );
    }

    // Get the authenticated provider's transaction history
    @GetMapping("/me/transactions")
    @Operation(
            summary = "Get my credit transaction history",
            description = "Returns the authenticated service provider's credit transactions, ordered from newest to oldest."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Transaction history retrieved successfully."),
            @ApiResponse(responseCode = "401", description = "Authentication required."),
            @ApiResponse(responseCode = "403", description = "Service-provider access required."),
            @ApiResponse(responseCode = "404", description = "Provider profile not found.")
    })
    public ResponseEntity<List<CreditTransactionResponseDto>> getMyTransactionHistory(
            @AuthenticationPrincipal UserPrincipal principal
    ) {

        return ResponseEntity.ok(
                creditService.getTransactionHistory(principal.getUserId())
        );
    }
}

