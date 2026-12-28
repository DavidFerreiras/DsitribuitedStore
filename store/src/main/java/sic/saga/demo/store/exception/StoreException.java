package sic.saga.demo.store.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.BAD_REQUEST)
public class StoreException extends RuntimeException {
    public StoreException() {
        super();
    }
    public StoreException(String message) {
        super(message);
    }
    public StoreException(String message, Throwable cause) {
        super(message, cause);
    }
}