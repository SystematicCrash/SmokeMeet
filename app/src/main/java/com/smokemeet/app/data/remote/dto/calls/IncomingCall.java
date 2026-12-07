package com.smokemeet.app.data.remote.dto.calls;

import com.smokemeet.app.domain.calls.CallSession;
import com.smokemeet.app.domain.calls.MediaType;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Server-to-callee notification emitted when a call begins ringing.
 */
public record IncomingCall(
        @NotNull UUID callId,
        @NotNull UUID from,
        @NotNull MediaType mediaType
) {

    @NotNull
    public CallSession toDomain(@NotNull UUID localUserId, long createdAtMillis) {
        return CallSession.incoming(callId, from, localUserId, mediaType, createdAtMillis);
    }
}
