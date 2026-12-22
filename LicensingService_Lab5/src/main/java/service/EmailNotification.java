package service;

import model.Contacts;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class EmailNotification implements NotificationService {
    @Override
    public void sendNotification(String message, String recipient) {
        Contacts.email(recipient);
        log.info("[{}] Начинаем отправку чека", Thread.currentThread().getName());
        try {
            Thread.sleep(2000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }
        log.info("[EMAIL] На адрес {} отправлено письмо: {}", recipient, message);
    }
}
