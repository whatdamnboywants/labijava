package model;

import exception.InvalidSubscriptionException;
import exception.PromoCodeExpiredException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public abstract class SoftwareLicense {
    private final String softwareName;
    private final double baseLicensePrice;
    private final String planName;
    private double balance;
    private final List<CloudSync> appliedSyncs = new ArrayList<>();
    private final List<PromoCode> promoCodes = new ArrayList<>();

    protected SoftwareLicense(String softwareName, double baseLicensePrice, String planName, double balance) {
        if (softwareName == null || softwareName.isBlank()) {
            throw new InvalidSubscriptionException("Название софта не может быть пустым");
        }
        if (baseLicensePrice <= 0) {
            throw new InvalidSubscriptionException("Базовая цена должна быть больше 0: " + baseLicensePrice);
        }
        if (balance < 0) {
            throw new InvalidSubscriptionException("Баланс не может быть отрицательным: " + balance);
        }
        this.softwareName = softwareName;
        this.baseLicensePrice = baseLicensePrice;
        this.planName = (planName == null || planName.isBlank()) ? "INDIVIDUAL" : planName.toUpperCase();
        this.balance = balance;
    }

    public void addSync(CloudSync sync) {
        if (sync == null) {
            throw new IllegalArgumentException("CloudSync не может быть null");
        }
        appliedSyncs.add(sync);
    }

    public void addPromoCode(PromoCode promoCode) {
        if (promoCode == null) {
            throw new IllegalArgumentException("PromoCode не может быть null");
        }
        promoCodes.add(promoCode);
    }

    protected double calculateBaseWithSyncsAndPromos(double planMultiplier) throws PromoCodeExpiredException {
        double total = baseLicensePrice * planMultiplier;
        for (CloudSync sync : appliedSyncs) {
            total += sync.getBaseSyncPrice();
        }
        for (PromoCode promo : promoCodes) {
            if (promo.isExpired()) {
                throw new PromoCodeExpiredException("Промокод просрочен: " + promo.getCode());
            }
            total = total * (1.0 - promo.getDiscountPercent() / 100.0);
        }
        return Math.round(Math.max(0.0, total) * 100.0) / 100.0;
    }

    public abstract double calculateSoftwarePrice() throws PromoCodeExpiredException;

    public String getSoftwareName() {
        return softwareName;
    }

    public double getBaseLicensePrice() {
        return baseLicensePrice;
    }

    public String getPlanName() {
        return planName;
    }

    public double getBalance() {
        return balance;
    }

    public void setBalance(double balance) {
        if (balance < 0) {
            throw new InvalidSubscriptionException("Баланс не может быть отрицательным: " + balance);
        }
        this.balance = balance;
    }

    public List<CloudSync> getAppliedSyncs() {
        return Collections.unmodifiableList(appliedSyncs);
    }

    public List<PromoCode> getPromoCodes() {
        return Collections.unmodifiableList(promoCodes);
    }
}
