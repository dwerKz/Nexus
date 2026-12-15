package ro.tuc.ds2026.controllers.handlers.exceptions.model;

public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) { super(message); }
}
