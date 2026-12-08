package MbemX2.example.JobForMe.Config;

import MbemX2.example.JobForMe.Service.SmsService;
import MbemX2.example.JobForMe.Service.TwilioSmsService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * Real SMS delivery for verification codes, in any profile, as soon as the Twilio credentials are
 * set in the environment (TWILIO_ACCOUNT_SID, TWILIO_AUTH_TOKEN, TWILIO_FROM_NUMBER). Without them
 * no provider exists in production and code requests answer 503: nothing pretends a code was sent.
 * It takes precedence over the development logger when both exist.
 */
@Configuration
public class SmsProviderConfig {

    @Bean
    @Primary
    @ConditionalOnExpression(
            "!'${app.sms.twilio.account-sid:}'.isBlank()"
                    + " and !'${app.sms.twilio.auth-token:}'.isBlank()"
                    + " and !'${app.sms.twilio.from-number:}'.isBlank()")
    SmsService twilioSmsService(
            @Value("${app.sms.twilio.base-url:https://api.twilio.com}") String baseUrl,
            @Value("${app.sms.twilio.account-sid}") String accountSid,
            @Value("${app.sms.twilio.auth-token}") String authToken,
            @Value("${app.sms.twilio.from-number}") String fromNumber) {
        return new TwilioSmsService(baseUrl, accountSid, authToken, fromNumber);
    }
}
