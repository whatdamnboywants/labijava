package model;

import exception.PromoCodeExpiredException;
import lombok.Getter;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

@Getter
@ToString(callSuper = true)
@SuperBuilder
public class UserSubscription extends SoftwareLicense {
    public UserSubscription(String softwareName, double baseLicensePrice, double balance) {
        super(softwareName, baseLicensePrice, "INDIVIDUAL", balance);
    }

    public UserSubscription(String softwareName, double baseLicensePrice, String planName, double balance) {
        super(softwareName, baseLicensePrice, planName, balance);
    }

    @Override
    public double calculateSoftwarePrice() throws PromoCodeExpiredException {
        return calculateBaseWithSyncsAndPromos(1.0);
    }
}
