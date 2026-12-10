import exception.DuplicateSubscriptionException;
import exception.InsuficientFundsException;
import exception.InvalidEmailException;
import exception.InvalidPromocodeException;
import exception.InvalidSubscriptionException;
import exception.PromoCodeExpiredException;
import exception.SubscriptionNotFoundException;
import java.time.LocalDate;
import licenseserver.LicenseServer;
import model.CloudSync;
import model.CorporateSubscription;
import model.PromoCode;
import model.UserSubscription;
import service.impl.EmailNotification;

public class main {
    public static void main(String[] args) {
        LicenseServer server = new LicenseServer(new EmailNotification());

        try {
            UserSubscription userSub = new UserSubscription("DAW Pro", 50.0, 200.0);
            userSub.addSync(new CloudSync("Cloud 1TB", 15.0));
            userSub.addPromoCode(new PromoCode("SAVE10", 10.0, LocalDate.now().plusDays(10)));
            server.registerLicense("user@example.com", userSub);
            server.processPayment("user@example.com");
        } catch (Exception e) {
            System.out.println("Ошибка в валидном сценарии: " + e.getMessage());
        } finally {
            System.out.println("Проверка валидного сценария завершена.");
        }

        try {
            new UserSubscription("Bad Price App", -10.0, 100.0);
        } catch (InvalidSubscriptionException e) {
            System.out.println("Поймано InvalidSubscriptionException: " + e.getMessage());
        } finally {
            System.out.println("Блок finally для InvalidSubscriptionException.");
        }

        try {
            new PromoCode("bad code!", 20.0, LocalDate.now().plusDays(5));
        } catch (InvalidPromocodeException e) {
            System.out.println("Поймано InvalidPromoCodeException: " + e.getMessage());
        } finally {
            System.out.println("Блок finally для InvalidPromoCodeException.");
        }

        try {
            server.findByEmail("wrong-email");
        } catch (InvalidEmailException | SubscriptionNotFoundException e) {
            System.out.println("Поймано исключение email/поиска: " + e.getMessage());
        } finally {
            System.out.println("Блок finally для проверки email.");
        }

        try {
            server.registerLicense("user@example.com", new UserSubscription("Clone", 30.0, 100.0));
        } catch (DuplicateSubscriptionException e) {
            System.out.println("Поймано DuplicateSubscriptionException: " + e.getMessage());
        } finally {
            System.out.println("Блок finally для DuplicateSubscriptionException.");
        }

        try {
            server.findByEmail("missing@example.com");
        } catch (SubscriptionNotFoundException e) {
            System.out.println("Поймано SubscriptionNotFoundException: " + e.getMessage());
        } finally {
            System.out.println("Блок finally для SubscriptionNotFoundException.");
        }

        try {
            UserSubscription expiredSub = new UserSubscription("Synth Suite", 80.0, 500.0);
            expiredSub.addPromoCode(new PromoCode("OLD20", 20.0, LocalDate.now().minusDays(1)));
            server.registerLicense("expired@example.com", expiredSub);
            server.processPayment("expired@example.com");
        } catch (Exception e) {
            System.out.println("Поймано PromoCodeExpiredException: " + e.getMessage());
        } finally {
            System.out.println("Блок finally для PromoCodeExpiredException.");
        }

        try {
            CorporateSubscription brokeCorp = new CorporateSubscription("Studio Suite", 100.0, "BUSINESS", 10.0, 2);
            server.registerLicense("broke@example.com", brokeCorp);
            server.processPayment("broke@example.com");
        } catch (Exception e) {
            System.out.println("Поймано InsufficientFundsException: " + e.getMessage());
        } finally {
            System.out.println("Блок finally для InsufficientFundsException.");
        }

        LicenseServer.printGlobalStats();
    }
}
