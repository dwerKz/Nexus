package ro.tuc.ds2026.controllers.handlers.exceptions.model;

public class ServiceUnavailableException extends RuntimeException {
    public ServiceUnavailableException(String message, Throwable cause) { super(message, cause); }
}
