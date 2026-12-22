package web.dto;

import java.util.List;
import model.CloudSync;
import model.CorporateSubscription;
import model.PromoCode;
import model.SoftwareLicense;

public record LicenseResponse(String email, String phone, String ownerName, String softwareName,
                              String type, String planName, double basePrice, int licensesCount,
                              List<CloudSync> options, List<PromoCode> promoCodes,
                              double balance, boolean paid) {
    public static LicenseResponse from(SoftwareLicense license) {
        boolean corporate = license instanceof CorporateSubscription;
        return new LicenseResponse(license.getEmail(), license.getPhone(), license.getOwnerName(),
                license.getSoftwareName(), corporate ? "CORPORATE" : "USER", license.getPlanName(),
                license.getBaseLicensePrice(), corporate ? ((CorporateSubscription) license).getSeatsCount() : 1,
                license.getAppliedSyncs(), license.getPromoCodes(), license.getBalance(), license.isPaid());
    }
}
