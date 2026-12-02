package MbemX2.example.JobForMe.Config;

import MbemX2.example.JobForMe.Service.SmsService;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/**
 * Reports at start-up when no SMS provider is available, so the problem is seen before users
 * try to register: without one, every request for a verification code returns 503.
 */
@Slf4j
@Component
public class SmsStartupCheck {

    private final ObjectProvider<SmsService> smsServiceProvider;
    private final Environment environment;

    public SmsStartupCheck(ObjectProvider<SmsService> smsServiceProvider, Environment environment) {
        this.smsServiceProvider = smsServiceProvider;
        this.environment = environment;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void checkSmsProvider() {
        log.atLevel(level()).log(message());
    }

    /** Package-visible for tests. */
    org.slf4j.event.Level level() {
        if (smsServiceProvider.getIfAvailable() != null) {
            return org.slf4j.event.Level.INFO;
        }
        return environment.acceptsProfiles(Profiles.of("dev", "test"))
                ? org.slf4j.event.Level.WARN
                : org.slf4j.event.Level.ERROR;
    }

    String message() {
        SmsService service = smsServiceProvider.getIfAvailable();
        return service != null
                ? "SMS provider: " + service.getClass().getSimpleName() + "."
                : "No SMS provider is configured: registration, login and phone-change codes cannot be sent "
                        + "and those requests will return HTTP 503.";
    }
}
