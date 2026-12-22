package repository;

import exception.DataAccessException;
import exception.DuplicateSubscriptionException;
import exception.InsuficientFundsException;
import exception.InvalidEmailException;
import exception.InvalidSubscriptionException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import licenseserver.LicenseServer;
import licenseserver.PaymentReceipt;
import model.CloudSync;
import model.CorporateSubscription;
import model.PromoCode;
import model.SoftwareLicense;
import model.UserSubscription;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SubscriptionRepositoryTest {
    private SubscriptionRepository repository;
    private LicenseServer server;
    private List<String> destinations;

    @BeforeEach
    void setUp() {
        repository = new SubscriptionRepository("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        repository.initDatabase();
        destinations = new java.util.concurrent.CopyOnWriteArrayList<>();
        server = new LicenseServer((message, recipient) -> destinations.add(recipient),
                (message, recipient) -> destinations.add(recipient), repository);
    }

    @org.junit.jupiter.api.AfterEach
    void tearDown() { server.close(); }

    private UserSubscription example() {
        var sub = new UserSubscription("Editor", 100, "STANDARD", 300);
        sub.setOwnerName("Анна О'Нил");
        sub.setPhone("8 (900) 000-00-01");
        return sub;
    }

    @Test
    void loadsUserWithTwoOptionsAndPromoAtTheSamePrice() throws Exception {
        var sub = example();
        sub.addSync(new CloudSync("Облачная копия", 20));
        sub.addSync(new CloudSync("Архив", 30));
        var expiry = LocalDate.now().plusDays(10);
        sub.addPromoCode(new PromoCode("SAVE10", 10, expiry));
        server.registerSubscription(" Anna@Example.Test ", sub);
        var saved = server.findByEmail("anna@example.test");

        assertInstanceOf(UserSubscription.class, saved);
        assertEquals(135.0, sub.calculateSoftwarePrice(), 0.0001);
        assertEquals(sub.calculateSoftwarePrice(), saved.calculateSoftwarePrice(), 0.0001);
        assertEquals(List.of("Облачная копия", "Архив"),
                saved.getAppliedSyncs().stream().map(CloudSync::getSyncPlanName).toList());
        assertEquals("SAVE10", saved.getPromoCodes().get(0).getCode());
        assertEquals(expiry, saved.getPromoCodes().get(0).getExpirationDate());
        assertEquals("Анна О'Нил", saved.getOwnerName());
        assertEquals("+79000000001", saved.getPhone());
        assertEquals("anna@example.test", saved.getEmail());
        assertEquals("STANDARD", saved.getPlanName());
        assertFalse(saved.isPaid());
    }

    @Test
    void preservesCorporateSeatsAndAllDiscountsInOrder() throws Exception {
        var sub = new CorporateSubscription("Compiler", 100, "ENTERPRISE", 2000, 3);
        sub.addSync(new CloudSync("Sync", 10));
        for (String code : List.of("AAA", "BBB", "CCC")) {
            sub.addPromoCode(new PromoCode(code, 10, LocalDate.now().plusDays(90)));
        }
        repository.save("team@example.test", sub);
        repository.initDatabase();
        var saved = assertInstanceOf(CorporateSubscription.class, repository.findAll().get(0));
        assertEquals(3, saved.getSeatsCount());
        assertEquals(List.of("AAA", "BBB", "CCC"), saved.getPromoCodes().stream().map(PromoCode::getCode).toList());
        assertEquals(677.97, saved.calculateSoftwarePrice(), 0.0001);
        assertEquals(sub.calculateSoftwarePrice(), saved.calculateSoftwarePrice(), 0.0001);
    }

    @Test
    void invalidRegistrationsLeaveDatabaseEmpty() {
        var sub = example();
        assertThrows(InvalidEmailException.class, () -> server.registerSubscription("bad", sub));
        sub.setPhone("abcdef");
        assertThrows(InvalidSubscriptionException.class, () -> server.registerSubscription("x@example.test", sub));
        sub.setPhone("+79000000001");
        sub.setOwnerName("  ");
        assertThrows(InvalidSubscriptionException.class, () -> server.registerSubscription("x@example.test", sub));
        var bad = UserSubscription.builder().softwareName("Editor").baseLicensePrice(Double.NaN).balance(50).build();
        assertThrows(InvalidSubscriptionException.class, () -> server.registerLicense("x@example.test", bad));
        assertTrue(repository.findAll().isEmpty());
    }

    @Test
    void rollsBackWholeRegistrationWhenAnOptionCannotBeWritten() {
        var sub = example();
        sub.addSync(new CloudSync("First", 1));
        sub.addSync(new CloudSync("X".repeat(256), 2));
        assertThrows(DataAccessException.class, () -> server.registerSubscription("rollback@example.test", sub));
        assertTrue(repository.findByEmail("rollback@example.test").isEmpty());
    }

    @Test
    void duplicateDoesNotReplaceExistingOptions() throws Exception {
        var sub = example();
        sub.addSync(new CloudSync("Старая опция", 42));
        server.registerSubscription("a@example.test", sub);
        assertThrows(DuplicateSubscriptionException.class, () -> server.registerSubscription("A@EXAMPLE.TEST", example()));
        assertEquals(1, server.getRegisteredCount());
        assertEquals(142.0, server.findByEmail("a@example.test").calculateSoftwarePrice());
    }

    @Test
    void successfulPaymentPersistsBalanceAndNotifiesBothContacts() throws Exception {
        server.registerSubscription("pay@example.test", example());
        PaymentReceipt receipt = server.processPaymentByEmail("pay@example.test");
        SoftwareLicense saved = server.findByEmail("pay@example.test");
        assertEquals(100.0, receipt.amount());
        assertEquals(200.0, receipt.balance());
        assertEquals(receipt.balance(), saved.getBalance());
        assertTrue(saved.isPaid());
        assertTrue(receipt.smsSent());
        server.close();
        assertEquals(2, destinations.size());
        assertTrue(destinations.containsAll(List.of("pay@example.test", "+79000000001")));
    }

    @Test
    void rejectedPaymentDoesNotChangeBalanceStatusOrSendNotifications() throws Exception {
        var sub = example();
        sub.setBalance(99.99);
        server.registerSubscription("pay@example.test", sub);
        assertThrows(InsuficientFundsException.class, () -> server.processPayment("pay@example.test"));
        var saved = server.findByEmail("pay@example.test");
        assertEquals(99.99, saved.getBalance());
        assertFalse(saved.isPaid());
        assertTrue(destinations.isEmpty());
    }

    @Test
    void simultaneousDebitsCannotSpendTheSameBalanceTwice() throws Exception {
        var sub = example();
        sub.setBalance(100);
        server.registerSubscription("last@example.test", sub);
        var pool = Executors.newFixedThreadPool(2);
        try {
            Callable<Boolean> pay = () -> repository.debit("last@example.test", 100).isPresent();
            var results = pool.invokeAll(List.of(pay, pay));
            assertNotEquals(results.get(0).get(), results.get(1).get());
            assertEquals(0.0, server.findByEmail("last@example.test").getBalance());
        } finally {
            pool.shutdownNow();
        }
    }
}
