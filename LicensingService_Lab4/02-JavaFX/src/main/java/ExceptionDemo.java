import exception.*;
import java.time.LocalDate;
import licenseserver.LicenseServer;
import model.PromoCode;
import model.UserSubscription;
import repository.SubscriptionRepository;
import service.EmailNotification;
import service.SmsNotification;

final class ExceptionDemo {
    @FunctionalInterface
    private interface Scenario {
        void run() throws Exception;
    }

    private static void show(Class<? extends Exception> expected, Scenario scenario) throws Exception {
        try {
            scenario.run();
        } catch (Exception error) {
            if (!expected.isInstance(error)) {
                throw error;
            }
            System.out.println(error.getClass().getSimpleName() + " — " + error.getMessage());
            return;
        }
        throw new IllegalStateException("Ожидалось исключение " + expected.getSimpleName());
    }

    static void run() throws Exception {
        var repo = new SubscriptionRepository("jdbc:h2:mem:examples;DB_CLOSE_DELAY=-1", "sa", "");
        repo.initDatabase();
        var server = new LicenseServer(new EmailNotification(), new SmsNotification(), repo);
        var basic = new UserSubscription("Editor", 100, 10);
        basic.setOwnerName("Пример");
        basic.setPhone("+79000000001");
        show(InvalidEmailException.class, () -> server.registerSubscription("без-адреса", basic));
        show(InvalidSubscriptionException.class, () -> new UserSubscription("Editor", -1, 10));
        show(InvalidPromocodeException.class, () -> new PromoCode("SALE", 101, LocalDate.now()));
        show(SubscriptionNotFoundException.class, () -> server.processPayment("missing@example.test"));
        server.registerSubscription("example@example.test", basic);
        show(DuplicateSubscriptionException.class, () -> server.registerSubscription("EXAMPLE@example.test", basic));
        show(InsuficientFundsException.class, () -> server.processPayment("example@example.test"));
        var old = new UserSubscription("Editor", 100, 200);
        old.setPhone("+79000000002");
        old.addPromoCode(new PromoCode("OLD10", 10, LocalDate.now().minusDays(1)));
        server.registerSubscription("expired@example.test", old);
        show(PromoCodeExpiredException.class, () -> server.processPayment("expired@example.test"));
        System.out.println("В демонстрационной базе сохранены только две корректно зарегистрированные лицензии.");
    }
}
