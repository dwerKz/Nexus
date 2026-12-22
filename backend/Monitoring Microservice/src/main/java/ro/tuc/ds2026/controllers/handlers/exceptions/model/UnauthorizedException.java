package ro.tuc.ds2026.controllers.handlers.exceptions.model;

public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) { super(message); }
}
