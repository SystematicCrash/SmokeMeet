package com.smokemeet.app.data.remote.dto.users;

import com.smokemeet.app.domain.users.User;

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
