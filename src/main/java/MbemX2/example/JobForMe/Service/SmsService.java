package MbemX2.example.JobForMe.Service;

/**
 * Sends a text message to a phone number.
 *
 * <p>Contract for every implementation: return normally only when the provider has accepted
 * the message, and throw an exception otherwise. Never report success without a real
 * delivery. The caller turns any failure into HTTP 503 and stores nothing.</p>
 *
 * <p>Implementations: {@code DevelopmentSmsService} (profile {@code dev} only; writes the
 * message to the log) and the test double. No production provider exists yet: outside
 * {@code dev}, requesting a code returns 503 until one is added.</p>
 */
public interface SmsService {

    void sendSms(String phoneNumber, String message);
}
