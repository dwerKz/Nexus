package ro.tuc.ds2026.services;

import java.util.Optional;

public interface AiAssistant {

    Optional<String> reply(String message);
}
