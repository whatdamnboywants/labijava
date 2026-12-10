package service.impl;

import service.NotificationService;

public class SmsNotification implements NotificationService {
    @Override
    public void sendNotification(String message, String recipient) {
        if (recipient == null
                || (!recipient.startsWith("+7") && !recipient.startsWith("8"))
                || (recipient.length() < 11 || recipient.length() > 15)) {
            throw new IllegalArgumentException("Некорректный номер телефона: " + recipient);
        }

        System.out.printf("[SMS] На номер %s отправлено сообщение: %s%n", recipient, message);
    }
}
