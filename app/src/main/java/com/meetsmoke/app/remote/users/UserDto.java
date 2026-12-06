package com.meetsmoke.app.remote.users;

import com.meetsmoke.app.domain.users.User;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Wire DTO representing a public user in {@code users_update} payloads.
 */
public record UserDto(
        @NotNull UUID userId,
        @NotNull String displayName,
        boolean online
) {

    @NotNull
    public User toDomain() {
        return new User(userId, displayName, online);
    }
}
