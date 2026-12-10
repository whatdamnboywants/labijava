package model;

import exception.InvalidSubscriptionException;
import exception.PromoCodeExpiredException;

public class CorporateSubscription extends SoftwareLicense {
    private final int seatsCount;

    public CorporateSubscription(String softwareName, double baseLicensePrice, String planName, double balance, int seatsCount) {
        super(softwareName, baseLicensePrice, planName, balance);
        if (seatsCount < 1) {
            throw new InvalidSubscriptionException("Количество рабочих мест должно быть >= 1");
        }
        this.seatsCount = seatsCount;
    }

    public int getSeatsCount() {
        return seatsCount;
    }

    @Override
    public double calculateSoftwarePrice() throws PromoCodeExpiredException {
        double multiplier = "ENTERPRISE".equalsIgnoreCase(getPlanName()) ? 3.0 : 1.8;
        double base = calculateBaseWithSyncsAndPromos(multiplier);
        return Math.round((base * seatsCount) * 100.0) / 100.0;
    }
}
