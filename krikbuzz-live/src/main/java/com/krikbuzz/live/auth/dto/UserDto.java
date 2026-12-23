package com.krikbuzz.live.auth.dto;

import com.krikbuzz.live.user.Role;
import com.krikbuzz.live.user.User;

public record UserDto(
        Long id,
        String email,
        String name,
        Role role
) {
    public static UserDto from(User user) {
        return new UserDto(user.getId(), user.getEmail(), user.getName(), user.getRole());
    }
}
