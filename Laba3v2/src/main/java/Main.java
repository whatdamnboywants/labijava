import exception.DuplicateSubscriptionException;
import java.time.LocalDate;
import licenseserver.LicenseServer;
import model.CloudSync;
import model.CorporateSubscription;
import model.PromoCode;
import model.SoftwareLicense;
import model.UserSubscription;
import net.datafaker.Faker;
import service.EmailNotification;

public class Main {
    public static void main(String[] args) {
        LicenseServer server = new LicenseServer(new EmailNotification());
        Faker faker = new Faker();

        int targetUsers = 55;
        while (server.getRegisteredCount() < targetUsers) {
            String email = server.getRegisteredCount() + "_" + faker.internet().emailAddress();
            String product = faker.app().name() + " (" + faker.funnyName().name() + ")";
            double basePrice = Math.round(faker.number().randomDouble(2, 20, 200) * 100.0) / 100.0;
            double balance = 5000.0;

            SoftwareLicense license;
            if (faker.bool().bool()) {
                license = UserSubscription.builder()
                        .softwareName(product)
                        .baseLicensePrice(basePrice)
                        .balance(balance)
                        .build();
            } else {
                String plan = faker.bool().bool() ? "BUSINESS" : "ENTERPRISE";
                int seats = faker.number().numberBetween(2, 10);
                license = CorporateSubscription.builder()
                        .softwareName(product)
                        .baseLicensePrice(basePrice)
                        .planName(plan)
                        .balance(balance)
                        .seatsCount(seats)
                        .build();
            }

            if (faker.bool().bool()) {
                license.addSync(new CloudSync("Cloud Backup", 12.0));
            }
            if (faker.bool().bool()) {
                license.addPromoCode(new PromoCode("VIP10", 10.0, LocalDate.now().plusDays(14)));
            }

            try {
                server.registerLicense(email, license);
            } catch (DuplicateSubscriptionException ignored) {
                // Повторный email пропускаем и продолжаем набор уникальных записей
            }
        }

        System.out.println("Зарегистрировано лицензий: " + server.getRegisteredCount());
        System.out.println("VIP-клиентов (чек >= 150): " + server.findVipClients(150.0).size());
        System.out.println("Суммарная стоимость лицензий: " + server.calculateTotalRevenue());
        System.out.println("Разбивка по типам подписок: " + server.groupCountBySubscriptionType());
    }
}
