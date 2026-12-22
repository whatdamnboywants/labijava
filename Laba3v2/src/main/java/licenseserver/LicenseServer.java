package licenseserver;

import exception.DuplicateSubscriptionException;
import exception.InsuficientFundsException;
import exception.InvalidEmailException;
import exception.PromoCodeExpiredException;
import exception.SubscriptionNotFoundException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import model.SoftwareLicense;
import service.NotificationService;

@Slf4j
public class LicenseServer {
    private final Map<String, SoftwareLicense> licenses = new HashMap<>();
    private final NotificationService notificationService;

    public LicenseServer(NotificationService notificationService) {
        if (notificationService == null) {
            throw new IllegalArgumentException("NotificationService не может быть null");
        }
        this.notificationService = notificationService;
    }

    public void registerLicense(String email, SoftwareLicense license) throws DuplicateSubscriptionException {
        String key = normalizeEmail(email);
        if (license == null) {
            throw new IllegalArgumentException("Лицензия не может быть null");
        }
        if (licenses.containsKey(key)) {
            throw new DuplicateSubscriptionException("Email уже зарегистрирован: " + key);
        }
        licenses.put(key, license);
    }

    public SoftwareLicense findByEmail(String email) throws SubscriptionNotFoundException {
        String key = normalizeEmail(email);
        SoftwareLicense license = licenses.get(key);
        if (license == null) {
            throw new SubscriptionNotFoundException("Подписка не найдена для email: " + key);
        }
        return license;
    }

    public void processPayment(String email)
            throws SubscriptionNotFoundException, PromoCodeExpiredException, InsuficientFundsException {
        String key = normalizeEmail(email);
        SoftwareLicense license = findByEmail(key);
        double finalPrice = license.calculateSoftwarePrice();

        if (license.getBalance() < finalPrice) {
            throw new InsuficientFundsException(
                    "Недостаточно средств: нужно " + finalPrice + ", на балансе " + license.getBalance());
        }

        license.setBalance(Math.round((license.getBalance() - finalPrice) * 100.0) / 100.0);
        String receipt = String.format(
                "Оплата прошла: %s (%s) | Сумма: %.2f | Остаток: %.2f",
                license.getSoftwareName(), license.getPlanName(), finalPrice, license.getBalance()
        );
        notificationService.sendNotification(receipt, key);
    }

    private double safePrice(SoftwareLicense license) {
        try {
            return license.calculateSoftwarePrice();
        } catch (PromoCodeExpiredException e) {
            log.warn("Пропущен расчёт цены из-за просроченного промокода у {}: {}", license.getSoftwareName(), e.getMessage());
            return 0.0;
        }
    }

    public List<SoftwareLicense> findVipClients(double minPrice) {
        return licenses.values().stream()
                .filter(license -> safePrice(license) >= minPrice)
                .toList();
    }

    public double calculateTotalRevenue() {
        double sum = licenses.values().stream()
                .mapToDouble(this::safePrice)
                .sum();
        return Math.round(sum * 100.0) / 100.0;
    }

    public long countByPlanName(String targetPlan) {
        return licenses.values().stream()
                .filter(license -> license.getPlanName().equalsIgnoreCase(targetPlan))
                .count();
    }

    public Map<String, Long> groupCountBySubscriptionType() {
        return licenses.values().stream()
                .collect(Collectors.groupingBy(
                        license -> license.getClass().getSimpleName(),
                        Collectors.counting()
                ));
    }

    public int getRegisteredCount() {
        return licenses.size();
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank() || !email.contains("@") || !email.contains(".")) {
            throw new InvalidEmailException("Некорректный email: " + email);
        }
        return email.trim().toLowerCase();
    }
}
