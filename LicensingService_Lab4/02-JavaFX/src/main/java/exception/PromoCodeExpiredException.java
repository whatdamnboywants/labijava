package exception;

public class PromoCodeExpiredException extends Exception{
    public PromoCodeExpiredException(String message){
        super(message);
    }
}
