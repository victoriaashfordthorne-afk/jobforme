package MbemX2.example.JobForMe.exception;

/**
 * The user is identified but not allowed to perform this operation on this resource
 * (for example another user's data, or a suspended account). Returned as HTTP 403.
 *
 * <p>It extends {@link IllegalStateException} so that code and tests written against the
 * previous {@code IllegalStateException} keep working; only the HTTP status changes.</p>
 */
public class OperationForbiddenException extends IllegalStateException {

    public OperationForbiddenException(String message) {
        super(message);
    }
}
