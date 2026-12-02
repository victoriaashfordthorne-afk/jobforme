package MbemX2.example.JobForMe.Config;

import MbemX2.example.JobForMe.Service.SmsService;

import org.junit.jupiter.api.Test;
import org.slf4j.event.Level;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SmsStartupCheckTest {

    @SuppressWarnings("unchecked")
    private SmsStartupCheck check(SmsService service, String... profiles) {
        ObjectProvider<SmsService> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(service);
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(profiles);
        return new SmsStartupCheck(provider, environment);
    }

    @Test
    void missingProviderOutsideDevelopmentIsAnError() {
        SmsStartupCheck check = check(null, "prod");
        assertEquals(Level.ERROR, check.level());
        assertTrue(check.message().contains("503"));
    }

    @Test
    void missingProviderInDevelopmentIsAWarning() {
        assertEquals(Level.WARN, check(null, "dev").level());
    }

    @Test
    void anAvailableProviderIsReported() {
        SmsStartupCheck check = check(mock(SmsService.class), "prod");
        assertEquals(Level.INFO, check.level());
        assertTrue(check.message().startsWith("SMS provider: "));
    }
}
