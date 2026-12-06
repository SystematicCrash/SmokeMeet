package com.meetsmoke.app.remote.calls;

import com.meetsmoke.app.domain.calls.CallSession;
import com.meetsmoke.app.domain.calls.MediaType;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Client-to-server call initiation request payload.
 */
public record MakeCallRequest(
        @NotNull UUID to,
        @NotNull MediaType mediaType
) {

    @NotNull
    public CallSession toDomain(
            @NotNull UUID callId,
            @NotNull UUID localUserId,
            long createdAtMillis
    ) {
        return CallSession.outgoing(callId, localUserId, to, mediaType, createdAtMillis);
    }
}
