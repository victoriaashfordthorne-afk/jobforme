
package MbemX2.example.JobForMe.Security;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(

        @NotBlank(message = "JWT secret must not be empty.")
        @Size(
                min = 44,
                message = "JWT secret must contain at least 44 Base64 characters."
        )
        String secret,

        @Min(
                value = 1,
                message = "JWT expiration must be greater than zero."
        )
        @Max(
                value = 86400000,
                message = "JWT expiration cannot exceed 24 hours."
        )
        long expirationMs

) {
}
