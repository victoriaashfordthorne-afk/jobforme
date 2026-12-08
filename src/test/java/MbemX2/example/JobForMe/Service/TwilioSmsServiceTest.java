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

    @Test
    void aRefusedMessageThrowsSoTheUserIsNeverToldItWasSent() {
        status = 400;
        responseBody = "{\"code\":21608,\"message\":\"The number is unverified.\"}";

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> service().sendSms("+237690123456", "code"));

        assertTrue(error.getMessage().contains("HTTP 400"));
        assertTrue(error.getMessage().contains("21608"));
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
