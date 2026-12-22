package service;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class SmsNotification implements NotificationService {
    @Override
    public void sendNotification(String message, String recipient) {
        boolean valid = recipient != null
                && (recipient.startsWith("+7") || recipient.startsWith("8"))
                && recipient.length() >= 11 && recipient.length() <= 15;
        if (!valid) {
            log.error("Попытка отправки на некорректный номер: {}", recipient);
            throw new IllegalArgumentException("Некорректный номер телефона: " + recipient);
        }
        log.info("[SMS] На номер {} отправлено сообщение: {}", recipient, message);
    }
}
