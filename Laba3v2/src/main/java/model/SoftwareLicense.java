package model;

import exception.InvalidSubscriptionException;
import exception.PromoCodeExpiredException;
import java.util.ArrayList;
import java.util.List;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

@Getter
@Setter
@ToString
@SuperBuilder
public abstract class SoftwareLicense {
    private String softwareName;
    private double baseLicensePrice;

    @Builder.Default
    private String planName = "INDIVIDUAL";

    private double balance;

    @Builder.Default
    private List<CloudSync> appliedSyncs = new ArrayList<>();

    @Builder.Default
    private List<PromoCode> promoCodes = new ArrayList<>();

    protected SoftwareLicense(String softwareName, double baseLicensePrice, String planName, double balance) {
        this.softwareName = softwareName;
        this.baseLicensePrice = baseLicensePrice;
        this.planName = (planName == null || planName.isBlank()) ? "INDIVIDUAL" : planName.trim().toUpperCase();
        this.balance = balance;
        this.appliedSyncs = new ArrayList<>();
        this.promoCodes = new ArrayList<>();
        validate();
    }

    public String getPlanName() {
        return (planName == null || planName.isBlank()) ? "INDIVIDUAL" : planName.trim().toUpperCase();
    }

    protected void validate() {
        if (softwareName == null || softwareName.isBlank()) {
            throw new InvalidSubscriptionException("Название софта не может быть пустым");
        }
        if (baseLicensePrice <= 0) {
            throw new InvalidSubscriptionException("Базовая цена должна быть больше 0: " + baseLicensePrice);
        }
        if (balance < 0) {
            throw new InvalidSubscriptionException("Баланс не может быть отрицательным: " + balance);
        }
        if (planName == null || planName.isBlank()) {
            planName = "INDIVIDUAL";
        } else {
            planName = planName.trim().toUpperCase();
        }
        if (appliedSyncs == null) {
            appliedSyncs = new ArrayList<>();
        }
        if (promoCodes == null) {
            promoCodes = new ArrayList<>();
        }
    }

    public void addSync(CloudSync sync) {
        if (sync == null) {
            throw new IllegalArgumentException("CloudSync не может быть null");
        }
        if (appliedSyncs == null) {
            appliedSyncs = new ArrayList<>();
        }
        appliedSyncs.add(sync);
    }

    public void addPromoCode(PromoCode promoCode) {
        if (promoCode == null) {
            throw new IllegalArgumentException("PromoCode не может быть null");
        }
        if (promoCodes == null) {
            promoCodes = new ArrayList<>();
        }
        promoCodes.add(promoCode);
    }

    protected double calculateBaseWithSyncsAndPromos(double planMultiplier) throws PromoCodeExpiredException {
        validate();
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
}
