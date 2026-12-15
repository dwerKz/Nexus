package ro.tuc.ds2026.dtos.builder;

import ro.tuc.ds2026.dtos.UserResponseDTO;
import ro.tuc.ds2026.entities.User;

public class UserBuilder {

    private UserBuilder() { }

    public static UserResponseDTO toUserResponseDTO(User user) {
        return new UserResponseDTO(user.getId(), user.getUsername(), user.getEmail(), user.getRole());
    }
}
