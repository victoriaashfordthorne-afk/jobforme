package MbemX2.example.JobForMe.Service;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Twilio delivery of verification codes, against a local stand-in for api.twilio.com. */
class TwilioSmsServiceTest {

    private HttpServer server;
    private final AtomicReference<String> path = new AtomicReference<>();
    private final AtomicReference<String> authorization = new AtomicReference<>();
    private final AtomicReference<String> body = new AtomicReference<>();
    private volatile int status = 201;
    private volatile String responseBody = "{\"sid\":\"SM123\",\"status\":\"queued\"}";

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            path.set(exchange.getRequestURI().getPath());
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] reply = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, reply.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(reply);
            }
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private TwilioSmsService service() {
        return new TwilioSmsService("http://127.0.0.1:" + server.getAddress().getPort() + "/",
                "AC123", "secret-token", "+15005550006");
    }

    @Test
    void sendsTheCodeToTwilioWithBasicAuthentication() {
        service().sendSms("+237690123456", "Your JobForMe verification code is 123456.");

        assertEquals("/2010-04-01/Accounts/AC123/Messages.json", path.get());
        assertEquals("Basic " + Base64.getEncoder().encodeToString("AC123:secret-token".getBytes(StandardCharsets.UTF_8)),
                authorization.get());
        String form = URLDecoder.decode(body.get(), StandardCharsets.UTF_8);
        assertTrue(form.contains("To=+237690123456"), form);
        assertTrue(form.contains("From=+15005550006"), form);
        assertTrue(form.contains("Body=Your JobForMe verification code is 123456."), form);
    }

    /** Twilio's real error shape: the message repeats the recipient's number. */
    private static final String TWILIO_UNVERIFIED = "{\"code\": 21608, \"message\": \"The number +237690123456 is "
            + "unverified. Trial accounts cannot send messages to unverified numbers; verify +237690123456 at "
            + "twilio.com/user/account/phone-numbers/verified\", \"more_info\": \"https://www.twilio.com/docs/errors/21608\", "
            + "\"status\": 400}";

    @Test
    void aRefusedMessageThrowsSoTheUserIsNeverToldItWasSent() {
        status = 400;
        responseBody = TWILIO_UNVERIFIED;

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> service().sendSms("+237690123456", "code"));

        assertEquals("Twilio refused the SMS (HTTP 400, Twilio error 21608, see https://www.twilio.com/docs/errors/21608).",
                error.getMessage());
    }

    @Test
    void theRefusalNeverContainsThePhoneNumberOrTwilioText() {
        String described = TwilioSmsService.describeRefusal(400, TWILIO_UNVERIFIED);

        assertFalse(described.contains("690123456"), described);
        assertFalse(described.contains("unverified"), described);
        assertFalse(described.contains("Trial"), described);
        assertTrue(described.contains("21608"), "the useful error code is kept");

        // Not JSON, or no code: only the HTTP status, never the body.
        String plain = TwilioSmsService.describeRefusal(502, "<html>Bad gateway for +237690123456</html>");
        assertEquals("Twilio refused the SMS (HTTP 502).", plain);
        assertEquals("Twilio refused the SMS (HTTP 500).", TwilioSmsService.describeRefusal(500, null));
    }

    @Test
    void theLogsNeverContainTheFullNumberTheCodeOrTheToken() {
        ch.qos.logback.classic.Logger logger =
                (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(TwilioSmsService.class);
        ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender =
                new ch.qos.logback.core.read.ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            service().sendSms("+237690123456", "Your JobForMe verification code is 482193.");
        } finally {
            logger.detachAppender(appender);
        }

        String logs = appender.list.stream().map(ch.qos.logback.classic.spi.ILoggingEvent::getFormattedMessage)
                .reduce("", (a, b) -> a + "\n" + b);
        assertTrue(logs.contains("****3456"), logs);
        assertFalse(logs.contains("690123456"), logs);
        assertFalse(logs.contains("482193"), logs);
        assertFalse(logs.contains("secret-token"), logs);
    }

    @Test
    void anUnreachableTwilioThrows() {
        TwilioSmsService unreachable = new TwilioSmsService("http://127.0.0.1:1", "AC123", "t", "+15005550006");

        assertThrows(IllegalStateException.class, () -> unreachable.sendSms("+237690123456", "code"));
    }

    @Test
    void refusesAnEmptyNumberOrMessage() {
        assertThrows(IllegalArgumentException.class, () -> service().sendSms(" ", "code"));
        assertThrows(IllegalArgumentException.class, () -> service().sendSms("+237690123456", " "));
        assertNull(path.get(), "nothing is sent");
    }

    @Test
    void logsOnlyTheLastDigitsOfANumber() {
        assertEquals("****3456", TwilioSmsService.maskPhone("+237690123456"));
    }
}
