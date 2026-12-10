package model;

import exception.PromoCodeExpiredException;

public class UserSubscription extends SoftwareLicense {
    public UserSubscription(String softwareName, double baseLicensePrice, double balance) {
        super(softwareName, baseLicensePrice, "INDIVIDUAL", balance);
    }

    @Override
    public double calculateSoftwarePrice() throws PromoCodeExpiredException {
        return calculateBaseWithSyncsAndPromos(1.0);
    }
}
