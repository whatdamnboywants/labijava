package model;

import exception.InvalidEmailException;
import exception.InvalidSubscriptionException;
import java.util.Locale;
import java.util.regex.Pattern;

public final class Contacts {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@.]+(?:\\.[^\\s@.]+)+$");

    private Contacts() {}

    public static String email(String value) {
        String email = value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
        if (email.length() > 254 || !EMAIL.matcher(email).matches()) {
            throw new InvalidEmailException("Некорректный email: " + email);
        }
        return email;
    }

    public static String phone(String value) {
        String number = value == null ? "" : value.replaceAll("[ ()\\-]", "");
        if (!number.matches("(\\+7|8)[0-9]{10}")) {
            throw new InvalidSubscriptionException("Введите номер из 11 цифр с +7 или 8");
        }
        return "+7" + number.substring(number.length() - 10);
    }
}
