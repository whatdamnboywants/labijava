package service;

import exception.InvalidEmailException;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class EmailNotification implements NotificationService {
    @Override
    public void sendNotification(String message, String recipient) {
        if (recipient == null || !recipient.contains("@") || !recipient.contains(".")) {
            log.error("Попытка отправки на некорректный email: {}", recipient);
            throw new InvalidEmailException("Некорректный email: " + recipient);
        }
        log.info("[EMAIL] На адрес {} отправлено письмо: {}", recipient, message);
    }
}
