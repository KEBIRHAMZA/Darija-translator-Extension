package com.example.darija.dto;

import com.example.darija.user.User;
import java.util.List;

/** Public view of a user (used by register and /api/me). Never contains the password hash. */
public record UserResponse(String username, List<String> roles) {

    public static UserResponse from(User user) {
        return new UserResponse(user.username(), user.roleList());
    }
}
