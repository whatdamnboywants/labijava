package web;

import licenseserver.LicenseServer;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import exception.*;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.json.JavalinJackson;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import service.EmailNotification;

@Slf4j
public class SkyServiceWebApp {
    public static void main(String[] args) {
        LicenseServer server = new LicenseServer(new EmailNotification());
        Javalin app = create(server);
        Runtime.getRuntime().addShutdownHook(new Thread(app::stop));
        app.start("127.0.0.1", 8080);
    }

    public static Javalin create(LicenseServer server) {
        var controller = new SubscriptionController(server);
        var mapper = new ObjectMapper().findAndRegisterModules()
                .addMixIn(model.CloudSync.class, CloudSyncMixin.class)
                .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        Javalin app = Javalin.create(config -> {
            config.jsonMapper(new JavalinJackson(mapper, false));
            config.events.serverStopped(server::close);
        });
        app.get("/api/subscriptions", controller::list);
        app.get("/api/subscriptions/vip", controller::vip);
        app.post("/api/subscriptions", controller::create);
        app.post("/api/billing/pay", controller::pay);

        app.exception(InvalidSubscriptionException.class, SkyServiceWebApp::badRequest);
        app.exception(InvalidEmailException.class, SkyServiceWebApp::badRequest);
        app.exception(IllegalArgumentException.class, SkyServiceWebApp::badRequest);
        app.exception(DuplicateSubscriptionException.class, SkyServiceWebApp::badRequest);
        app.exception(InsuficientFundsException.class, SkyServiceWebApp::badRequest);
        app.exception(PromoCodeExpiredException.class, SkyServiceWebApp::badRequest);
        app.exception(NumberFormatException.class, (e, ctx) -> error(ctx, 400, "min должен быть числом"));
        app.exception(JsonProcessingException.class, (e, ctx) -> error(ctx, 400, "Проверьте JSON и типы полей"));
        app.exception(SubscriptionNotFoundException.class, (e, ctx) -> error(ctx, 404, e.getMessage()));
        app.exception(DataAccessException.class, SkyServiceWebApp::internalError);
        app.exception(Exception.class, SkyServiceWebApp::internalError);
        return app;
    }

    private static void badRequest(Exception e, Context ctx) {
        error(ctx, 400, e.getMessage());
    }

    private static void internalError(Exception e, Context ctx) {
        log.error("Ошибка обработки запроса", e);
        error(ctx, 500, "Внутренняя ошибка сервера");
    }

    private static void error(Context ctx, int status, String message) {
        ctx.status(status).json(Map.of("error", message));
    }
}
