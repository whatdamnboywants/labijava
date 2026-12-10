package service.impl;
import exception.InvalidEmailException;
import service.NotificationService;

public class EmailNotification implements NotificationService {
    @Override
    public void sendNotification(String message, String recipient){
        if(recipient == null || !recipient.contains("@") || !recipient.contains(".")){
        throw new InvalidEmailException("Некорректный адрес email: " + recipient);
        }
        System.out.printf("[EMAIL] На адрес %s отправлено письмо: %s%n", recipient, message);
    }
}
