package model;
import exception.InvalidPromocodeException;
import java.time.LocalDate;

public class PromoCode {
    private final String code;
    private final double discountPercent;
    private final LocalDate expirationDate;

    public PromoCode(String code, double discountPercent, LocalDate expirationDate) {
        if (code == null || !code.matches("^[A-Z0-9_-]{3,20}$")) {
            throw new InvalidPromocodeException("Некорректный промокод: " + code);
        }
        if (!Double.isFinite(discountPercent) || discountPercent < 0 || discountPercent > 100) {
            throw new InvalidPromocodeException("Скидка должна быть в диапазоне от 0 до 100%: " + discountPercent);
        }
        if (expirationDate == null) {
            throw new InvalidPromocodeException("Дата окончания промокода не может быть null");
        }
        this.code = code;
        this.discountPercent = discountPercent;
        this.expirationDate = expirationDate;
    }

    public boolean isExpired() {
        return expirationDate.isBefore(LocalDate.now());
    }

    public String getCode() {
        return code;
    }

    public double getDiscountPercent() {
        return discountPercent;
    }

    public LocalDate getExpirationDate() {
        return expirationDate;
    }
}
