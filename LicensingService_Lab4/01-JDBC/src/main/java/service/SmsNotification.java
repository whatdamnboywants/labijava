package service;

import lombok.extern.slf4j.Slf4j;
import model.Contacts;

@Slf4j
public class SmsNotification implements NotificationService {
    @Override
    public void sendNotification(String message, String recipient) {
        Contacts.phone(recipient);
        log.info("[SMS] На номер {} отправлено сообщение: {}", recipient, message);
    }
}
