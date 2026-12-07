package com.smokemeet.app.data.remote.dto.users;

import com.smokemeet.app.data.remote.dto.JsonPayloads;
import com.smokemeet.app.data.remote.dto.SocketPayload;

import org.jetbrains.annotations.NotNull;
import org.json.JSONObject;

import java.util.UUID;

/**
 * Client-to-server presence registration command payload.
 */
public record RegisterRequest(
        @NotNull UUID userId,
        @NotNull String displayName
) implements SocketPayload {

    public static final int MAX_DISPLAY_NAME_LENGTH = 50;

    @Override
    @NotNull
    public JSONObject toJson() {
        return JsonPayloads.of(
                "userId", userId,
                "displayName", displayName
        );
    }
}
