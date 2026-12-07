package com.smokemeet.app.data.remote.dto.users;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Client-to-server presence registration command payload.
 */
public record RegisterRequest(
        @NotNull UUID userId,
        @NotNull String displayName
) {

    public static final int MAX_DISPLAY_NAME_LENGTH = 50;
}
