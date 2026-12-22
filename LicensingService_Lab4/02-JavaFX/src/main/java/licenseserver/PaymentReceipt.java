package licenseserver;

public record PaymentReceipt(String email, double amount, double balance, boolean smsSent) {}
