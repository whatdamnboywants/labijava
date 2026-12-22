package model;

import exception.InvalidSubscriptionException;
import exception.PromoCodeExpiredException;
import lombok.Getter;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

@Getter
@ToString(callSuper = true)
@SuperBuilder
public class CorporateSubscription extends SoftwareLicense {
    private final int seatsCount;

    public CorporateSubscription(String softwareName, double baseLicensePrice, String planName, double balance, int seatsCount) {
        super(softwareName, baseLicensePrice, planName, balance);
        this.seatsCount = seatsCount;
        validateCorporate();
    }

    protected CorporateSubscription(CorporateSubscriptionBuilder<?, ?> b) {
        super(b);
        this.seatsCount = b.seatsCount;
        validateCorporate();
    }

    private void validateCorporate() {
        if (seatsCount < 1) {
            throw new InvalidSubscriptionException("Количество рабочих мест должно быть >= 1");
        }
    }

    @Override
    public double calculateSoftwarePrice() throws PromoCodeExpiredException {
        double multiplier = "ENTERPRISE".equalsIgnoreCase(getPlanName()) ? 3.0 : 1.8;
        double base = calculateBaseWithSyncsAndPromos(multiplier);
        return Math.round((base * seatsCount) * 100.0) / 100.0;
    }
}
