package service;

import model.Contacts;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class EmailNotification implements NotificationService {
    @Override
    public void sendNotification(String message, String recipient) {
        Contacts.email(recipient);
        log.info("[EMAIL] На адрес {} отправлено письмо: {}", recipient, message);
    }
}
