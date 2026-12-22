package exception;

public class InvalidPromocodeException extends RuntimeException{
    public InvalidPromocodeException(String message){
        super(message);
    }
}
