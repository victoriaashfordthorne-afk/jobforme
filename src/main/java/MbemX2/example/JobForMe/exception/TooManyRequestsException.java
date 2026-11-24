package MbemX2.example.JobForMe.exception;

/**
 * A rate limit was reached (for example OTP resend delays or temporary blocks).
 * Returned as HTTP 429.
 *
 * <p>It extends {@link IllegalStateException} so that code and tests written against the
 * previous {@code IllegalStateException} keep working; only the HTTP status changes.</p>
 */
public class TooManyRequestsException extends IllegalStateException {

    public TooManyRequestsException(String message) {
        super(message);
    }
}
