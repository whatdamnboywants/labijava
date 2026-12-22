package licenseserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import exception.*;

import java.time.LocalDate;
import model.CloudSync;
import model.CorporateSubscription;
import model.PromoCode;
import model.UserSubscription;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import repository.SubscriptionRepository;
import service.EmailNotification;
import service.SmsNotification;
import java.util.UUID;

class LicenseServerTest {
    private LicenseServer server;

    @BeforeEach
    void setUp() {
        var repository = new SubscriptionRepository("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        repository.initDatabase();
        server = new LicenseServer(new EmailNotification(), new SmsNotification(), repository);
    }

    @Test
    void shouldCalculatePriceWithSyncAndActivePromoCode() throws Exception {
        // Arrange
        UserSubscription sub = new UserSubscription("Editor", 100.0, 300.0);
        sub.addSync(new CloudSync("Sync", 20.0));
        sub.addPromoCode(new PromoCode("PROMO10", 10.0, LocalDate.now().plusDays(5)));

        // Act
        double price = sub.calculateSoftwarePrice();

        // Assert
        assertEquals(108.0, price, 0.001);
    }

    @Test
    void shouldThrowInvalidSubscriptionExceptionWhenPriceIsNonPositive() {
        // Arrange & Act & Assert
        assertThrows(InvalidSubscriptionException.class,
                () -> new UserSubscription("FreeApp", 0.0, 100.0));
    }

    @Test
    void shouldThrowSubscriptionNotFoundExceptionWhenEmailMissing() {
        // Arrange & Act & Assert
        assertThrows(SubscriptionNotFoundException.class,
                () -> server.findByEmail("unknown@example.com"));
    }

    @Test
    void shouldThrowDuplicateSubscriptionExceptionOnDuplicateEmail() throws Exception {
        // Arrange
        server.registerLicense("dup@example.com", new UserSubscription("App1", 50.0, 100.0));

        // Act & Assert
        assertThrows(DuplicateSubscriptionException.class,
                () -> server.registerLicense("dup@example.com", new UserSubscription("App2", 60.0, 100.0)));
    }

    @Test
    void shouldThrowPromoCodeExpiredExceptionWhenPromoIsOld() throws Exception {
        // Arrange
        UserSubscription sub = new UserSubscription("App", 50.0, 200.0);
        sub.addPromoCode(new PromoCode("OLD15", 15.0, LocalDate.now().minusDays(2)));
        server.registerLicense("old@example.com", sub);

        // Act & Assert
        assertThrows(PromoCodeExpiredException.class, () -> server.processPayment("old@example.com"));
    }

    @Test
    void shouldThrowInsufficientFundsExceptionAndFindVipClients() throws Exception {
        // Arrange
        UserSubscription cheap = new UserSubscription("Cheap", 40.0, 10.0);
        CorporateSubscription vip = new CorporateSubscription("VIP", 100.0, "BUSINESS", 500.0, 2);
        server.registerLicense("cheap@example.com", cheap);
        server.registerLicense("vip@example.com", vip);

        // Act
        int vipCount = server.findVipClients(150.0).size();
        double total = server.calculateTotalRevenue();

        // Assert
        assertEquals(1, vipCount);
        assertEquals(400.0, total, 0.001);
        assertThrows(InsuficientFundsException.class, () -> server.processPayment("cheap@example.com"));
    }
}
