package MbemX2.example.JobForMe.exception;

/**
 * A service the request depends on is not available or not configured (for example no SMS
 * provider). Returned as HTTP 503.
 *
 * <p>It extends {@link IllegalStateException} so that code and tests written against the
 * previous {@code IllegalStateException} keep working; only the HTTP status changes.</p>
 */
public class ServiceUnavailableException extends IllegalStateException {

    public ServiceUnavailableException(String message) {
        super(message);
    }
}
