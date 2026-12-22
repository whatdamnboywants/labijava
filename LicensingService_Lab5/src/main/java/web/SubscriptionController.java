package web;

import licenseserver.LicenseServer;
import licenseserver.PaymentReceipt;
import exception.InvalidSubscriptionException;
import io.javalin.http.Context;
import java.util.Map;
import model.CorporateSubscription;
import model.SoftwareLicense;
import model.UserSubscription;
import web.dto.CreateSubscriptionRequest;
import web.dto.PaymentRequest;
import web.dto.LicenseResponse;

public class SubscriptionController {
    // В задании баланс не передается. Это учебный стартовый кредит, одинаковый для всех.
    private static final double START_BALANCE = 20_000;
    private final LicenseServer server;

    public SubscriptionController(LicenseServer server) {
        this.server = server;
    }

    public void list(Context ctx) {
        ctx.json(server.getAllSubscriptions().stream().map(LicenseResponse::from).toList());
    }

    public void vip(Context ctx) {
        String value = ctx.queryParam("min");
        double min = value == null ? 1000 : Double.parseDouble(value);
        if (!Double.isFinite(min) || min < 0) {
            throw new IllegalArgumentException("min должен быть неотрицательным числом");
        }
        ctx.json(server.findVipClients(min).stream().map(LicenseResponse::from).toList());
    }

    public void create(Context ctx) throws Exception {
        var req = read(ctx, CreateSubscriptionRequest.class);
        if (req.ownerName() == null || req.ownerName().isBlank() || req.ownerName().length() > 255) {
            throw new InvalidSubscriptionException("Укажите владельца (до 255 символов)");
        }
        if (req.planName() == null || req.planName().isBlank() || req.planName().length() > 40) {
            throw new InvalidSubscriptionException("Укажите тариф (до 40 символов)");
        }
        SoftwareLicense sub;
        if ("CORPORATE".equalsIgnoreCase(req.type())) {
            int count = req.licensesCount() == null ? 0 : req.licensesCount();
            sub = new CorporateSubscription("SkyService", req.basePrice(), req.planName(), START_BALANCE, count);
        } else if ("USER".equalsIgnoreCase(req.type())) {
            sub = new UserSubscription("SkyService", req.basePrice(), req.planName(), START_BALANCE);
        } else {
            throw new InvalidSubscriptionException("Допустимые типы подписок — USER и CORPORATE");
        }
        sub.setOwnerName(req.ownerName());
        sub.setPhone(req.phone());
        if (req.options() != null) {
            for (var option : req.options()) {
                sub.addSync(option);
                if (option.getSyncPlanName().length() > 255) {
                    throw new InvalidSubscriptionException("Название опции длиннее 255 символов");
                }
            }
        }
        server.registerSubscription(req.email(), sub);
        ctx.status(201).json(Map.of("message", "Подписка создана", "email", sub.getEmail()));
    }

    public void pay(Context ctx) throws Exception {
        var request = read(ctx, PaymentRequest.class);
        PaymentReceipt receipt = server.processPaymentByEmail(request.email());
        ctx.json(Map.of("message", "Оплата проведена", "email", receipt.email(),
                "amount", receipt.amount(), "balance", receipt.balance()));
    }

    private <T> T read(Context ctx, Class<T> type) {
        T request = ctx.bodyAsClass(type);
        if (request == null) throw new IllegalArgumentException("Ожидался JSON-объект");
        return request;
    }
}
