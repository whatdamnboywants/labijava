package web;

import licenseserver.LicenseServer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import java.net.URI;
import java.net.http.*;
import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import repository.SubscriptionRepository;
import static org.junit.jupiter.api.Assertions.*;

class ApiTest {
    private static final String CORP = """
            {"email":"corp_web@skyservice.ru","phone":"+79991112233","ownerName":"ООО Вектор",
             "type":"CORPORATE","planName":"PREMIUM","basePrice":1500,"licensesCount":5,
             "options":[{"name":"4K Ultra HD","price":200}]}
            """;
    private static final String PAY = "{\"email\":\"corp_web@skyservice.ru\"}";
    private final HttpClient client = HttpClient.newHttpClient();
    private final ObjectMapper json = new ObjectMapper();
    private final CountDownLatch release = new CountDownLatch(1);
    private final CountDownLatch started = new CountDownLatch(1);
    private Javalin app;
    private String db;

    @BeforeEach
    void start() {
        db = "jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1";
        var repository = new SubscriptionRepository(db, "sa", "");
        repository.initDatabase();
        var server = new LicenseServer((message, recipient) -> {
            started.countDown();
            try {
                release.await(8, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, (message, recipient) -> {}, repository);
        app = SkyServiceWebApp.create(server).start("127.0.0.1", 0);
    }

    @AfterEach
    void stop() {
        release.countDown();
        app.stop();
    }

    private JsonNode request(String path, String body, int expected) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + app.port() + "/api/" + path))
                .timeout(java.time.Duration.ofSeconds(5));
        if (body != null) builder.header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        var response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(expected, response.statusCode(), response.body());
        var data = json.readTree(response.body());
        if (expected >= 400) assertTrue(data.path("error").isTextual());
        return data;
    }

    @Test
    void corporatePaymentReturnsWhileEmailIsBlocked() throws Exception {
        request("subscriptions", CORP, 201);
        var sub = request("subscriptions", null, 200).get(0);
        assertEquals(5, sub.get("licensesCount").asInt());
        assertEquals("4K Ultra HD", sub.at("/options/0/name").asText());
        assertEquals(1, request("subscriptions/vip", null, 200).size());
        assertEquals(0, request("subscriptions/vip?min=14501", null, 200).size());
        var receipt = request("billing/pay", PAY, 200);
        assertTrue(started.await(2, TimeUnit.SECONDS));
        assertEquals(14500, receipt.get("amount").asDouble());
        assertEquals(5500, receipt.get("balance").asDouble());
        assertTrue(request("subscriptions", null, 200).at("/0/paid").asBoolean());
        request("billing/pay", PAY, 400);
    }

    @Test
    void userAndBadRequests() throws Exception {
        request("billing/pay", PAY, 404);
        request("subscriptions", "{", 400);
        request("subscriptions", CORP.replace("200}", "-1}"), 400);
        request("subscriptions", CORP.replace("CORPORATE", "UNKNOWN"), 400);
        request("subscriptions/vip?min=abc", null, 400);
        String user = CORP.replace("CORPORATE", "USER").replace("1500", "100").replace(":5,", ":1,");
        request("subscriptions", user, 201);
        request("subscriptions", user, 400);
        assertEquals(0, request("subscriptions/vip", null, 200).size());
        assertEquals(300, request("billing/pay", PAY, 200).get("amount").asDouble());
    }

    @Test
    void databaseFailureIsReportedWithoutSqlDetails() throws Exception {
        try (var connection = java.sql.DriverManager.getConnection(db, "sa", "");
             var statement = connection.createStatement()) {
            statement.execute("DROP ALL OBJECTS");
        }
        assertEquals("Внутренняя ошибка сервера", request("subscriptions", null, 500).get("error").asText());
    }
}
