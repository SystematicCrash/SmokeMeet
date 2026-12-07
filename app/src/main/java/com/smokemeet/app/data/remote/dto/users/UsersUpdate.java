package com.smokemeet.app.data.remote.dto.users;

import com.smokemeet.app.domain.users.User;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Server-to-client snapshot DTO of currently registered online users.
 */
public record UsersUpdate(@NotNull List<UserDto> users) {

    @NotNull
    public List<User> toDomain() {
        List<User> mapped = new ArrayList<>(users.size());
        for (UserDto user : users) {
            mapped.add(user.toDomain());
        }
        return Collections.unmodifiableList(mapped);
    }
}
