package licenseserver;

import exception.DuplicateSubscriptionException;
import exception.InsuficientFundsException;
import exception.PromoCodeExpiredException;
import exception.SubscriptionNotFoundException;
import java.util.List;
import java.util.concurrent.*;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import model.Contacts;
import model.SoftwareLicense;
import repository.SubscriptionRepository;
import service.NotificationService;
import service.SmsNotification;

@Slf4j
public class LicenseServer implements AutoCloseable {
    private final ExecutorService notificationExecutor = Executors.newFixedThreadPool(3);

    @Override
    public void close() {
        notificationExecutor.shutdown();
        try {
            if (!notificationExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                notificationExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            notificationExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private final SubscriptionRepository repository;
    private final NotificationService emailNotification;
    private final NotificationService smsNotification;

    public LicenseServer(NotificationService notificationService) {
        this(notificationService, new SmsNotification(), SubscriptionRepository.openDefault());
    }

    public LicenseServer(NotificationService emailNotification, NotificationService smsNotification,
                         SubscriptionRepository repository) {
        this.emailNotification = Objects.requireNonNull(emailNotification);
        this.smsNotification = Objects.requireNonNull(smsNotification);
        this.repository = Objects.requireNonNull(repository);
    }

    // В прежнем API телефон мог отсутствовать. Новая регистрация проверяет его до сохранения.
    public void registerLicense(String email, SoftwareLicense license) throws DuplicateSubscriptionException {
        Objects.requireNonNull(license, "Лицензия не может быть null");
        String key = Contacts.email(email);
        repository.save(key, license);
        license.setEmail(key);
    }

    public void registerSubscription(String email, SoftwareLicense license) throws DuplicateSubscriptionException {
        license.setPhone(Contacts.phone(license.getPhone()));
        registerLicense(email, license);
    }

    public SoftwareLicense findByEmail(String email) throws SubscriptionNotFoundException {
        String key = Contacts.email(email);
        return repository.findByEmail(key)
                .orElseThrow(() -> new SubscriptionNotFoundException("Подписка не найдена для email: " + key));
    }

    public void processPayment(String email)
            throws SubscriptionNotFoundException, PromoCodeExpiredException, InsuficientFundsException {
        processPaymentByEmail(email);
    }

    public PaymentReceipt processPaymentByEmail(String email)
            throws SubscriptionNotFoundException, PromoCodeExpiredException, InsuficientFundsException {
        SoftwareLicense license = findByEmail(email);
        double price = license.calculateSoftwarePrice();
        String key = license.getEmail();
        OptionalDouble balance = repository.debit(key, price);
        if (balance.isEmpty()) {
            throw new InsuficientFundsException("Недостаточно средств: нужно " + price
                    + ", на балансе " + findByEmail(key).getBalance());
        }
        String message = String.format("Оплата прошла: %s (%s). Сумма %.2f руб., остаток %.2f руб.",
                license.getSoftwareName(), license.getPlanName(), price, balance.getAsDouble());
        CompletableFuture.runAsync(() -> emailNotification.sendNotification(message, key), notificationExecutor)
                .exceptionally(error -> {
                    log.error("Не удалось отправить чек", error);
                    return null;
                });
        boolean hasPhone = license.getPhone() != null;
        if (hasPhone) {
            smsNotification.sendNotification(message, license.getPhone());
        }
        return new PaymentReceipt(key, price, balance.getAsDouble(), hasPhone);
    }

    private double safePrice(SoftwareLicense license) {
        try {
            return license.calculateSoftwarePrice();
        } catch (PromoCodeExpiredException e) {
            log.warn("Пропущен расчёт цены для {}: {}", license.getSoftwareName(), e.getMessage());
            return 0.0;
        }
    }

    public List<SoftwareLicense> getAllSubscriptions() {
        return repository.findAll();
    }

    public List<SoftwareLicense> findVipClients(double minPrice) {
        return repository.findAll().stream().filter(license -> safePrice(license) >= minPrice).toList();
    }

    public double calculateTotalRevenue() {
        double sum = repository.findAll().stream().mapToDouble(this::safePrice).sum();
        return Math.round(sum * 100.0) / 100.0;
    }

    public long countByPlanName(String targetPlan) {
        return repository.findAll().stream().filter(license -> license.getPlanName().equalsIgnoreCase(targetPlan)).count();
    }

    public Map<String, Long> groupCountBySubscriptionType() {
        return repository.findAll().stream().collect(Collectors.groupingBy(
                license -> license.getClass().getSimpleName(), Collectors.counting()));
    }

    public int getRegisteredCount() {
        return repository.findAll().size();
    }
}
