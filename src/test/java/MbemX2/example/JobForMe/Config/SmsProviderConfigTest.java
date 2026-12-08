package MbemX2.example.JobForMe.Config;

import MbemX2.example.JobForMe.Service.SmsService;
import MbemX2.example.JobForMe.Service.TwilioSmsService;

import org.junit.jupiter.api.Test;

import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/** The SMS provider exists only when all three Twilio settings are present. */
class SmsProviderConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(SmsProviderConfig.class);

    @Test
    void noProviderWithoutTwilioSettings() {
        runner.run(context -> assertThat(context).doesNotHaveBean(SmsService.class));
    }

    @Test
    void noProviderWhenASettingIsMissingOrBlank() {
        runner.withPropertyValues("app.sms.twilio.account-sid=AC123", "app.sms.twilio.auth-token=token")
                .run(context -> assertThat(context).doesNotHaveBean(SmsService.class));
        runner.withPropertyValues("app.sms.twilio.account-sid=AC123", "app.sms.twilio.auth-token=token",
                        "app.sms.twilio.from-number= ")
                .run(context -> assertThat(context).doesNotHaveBean(SmsService.class));
    }

    @Test
    void twilioIsTheProviderWhenAllSettingsArePresent() {
        runner.withPropertyValues("app.sms.twilio.account-sid=AC123", "app.sms.twilio.auth-token=token",
                        "app.sms.twilio.from-number=+15005550006")
                .run(context -> assertThat(context).getBean(SmsService.class).isInstanceOf(TwilioSmsService.class));
    }
}
