import exception.DuplicateSubscriptionException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import licenseserver.LicenseServer;
import model.CloudSync;
import model.CorporateSubscription;
import model.PromoCode;
import model.SoftwareLicense;
import model.UserSubscription;
import net.datafaker.Faker;
import repository.SubscriptionRepository;
import service.EmailNotification;
import service.SmsNotification;

public class Main {
    public static void main(String[] args) throws Exception {
        if (args.length == 1 && "--errors".equals(args[0])) {
            ExceptionDemo.run();
            return;
        }
        if (args.length > 1 || (args.length == 1 && !"--seed".equals(args[0]))) {
            System.err.println("Запуск без параметров — отчёт, --seed — заполнение пустой базы, --errors — примеры исключений.");
            return;
        }

        try (LicenseServer server = new LicenseServer(new EmailNotification(), new SmsNotification(),
                SubscriptionRepository.openDefault())) {
            if (args.length == 1 && server.getRegisteredCount() == 0) {
                seed(server);
                // Уведомления для двух подписок. Обычный запуск только читает сохранённые данные.
                server.processPayment("client01@example.test");
                server.processPayment("client02@example.test");
            }
            System.out.println("Зарегистрировано лицензий: " + server.getRegisteredCount());
            System.out.printf(Locale.ROOT, "Прогнозируемая выручка: %.2f руб.%n", server.calculateTotalRevenue());
            System.out.println("Число лицензий PREMIUM: " + server.countByPlanName("PREMIUM"));
            System.out.println("По типам подписок: " + server.groupCountBySubscriptionType());
            List<SoftwareLicense> vip = server.findVipClients(1500.0);
            System.out.println("VIP-клиенты (сумма от 1500 руб.): " + vip.size());
            for (SoftwareLicense license : vip) {
                System.out.printf(Locale.ROOT, "%s | %s | %.2f руб.%n",
                        license.getEmail(), license.getOwnerName(), license.calculateSoftwarePrice());
            }
        }
    }

    private static void seed(LicenseServer server) throws DuplicateSubscriptionException {
        Faker faker = new Faker(Locale.ENGLISH, new Random(404));
        String[] plans = {"BASIC", "STANDARD", "PREMIUM"};
        for (int i = 1; i <= 30; i++) {
            String product = faker.app().name();
            double price = faker.number().numberBetween(100, 800);
            String plan = plans[(i - 1) % plans.length];
            boolean corporate = i % 3 == 0;
            SoftwareLicense license = corporate
                    ? new CorporateSubscription(product, price, plan, 50_000, faker.number().numberBetween(2, 9))
                    : new UserSubscription(product, price, plan, 5_000);
            license.setOwnerName(corporate ? faker.company().name() : faker.name().fullName());
            license.setPhone(String.format(Locale.ROOT, "+7900000%04d", i));
            if (i % 2 == 0) {
                license.addSync(new CloudSync("Облачная копия", 150));
            }
            if (i % 5 == 0) {
                license.addPromoCode(new PromoCode("VIP10", 10, LocalDate.now().plusMonths(6)));
            }
            server.registerSubscription(String.format(Locale.ROOT, "client%02d@example.test", i), license);
        }
    }
}
