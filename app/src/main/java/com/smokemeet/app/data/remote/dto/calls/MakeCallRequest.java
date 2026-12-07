package com.smokemeet.app.data.remote.dto.calls;

import com.smokemeet.app.data.remote.dto.JsonPayloads;
import com.smokemeet.app.data.remote.dto.SocketPayload;
import com.smokemeet.app.domain.calls.CallSession;
import com.smokemeet.app.domain.calls.MediaType;

import org.jetbrains.annotations.NotNull;
import org.json.JSONObject;

import java.util.UUID;

/**
 * Client-to-server call initiation request payload.
 */
public record MakeCallRequest(
        @NotNull UUID to,
        @NotNull MediaType mediaType
) implements SocketPayload {

    @NotNull
    public CallSession toDomain(
            @NotNull UUID callId,
            @NotNull UUID localUserId,
            long createdAtMillis
    ) {
        return CallSession.outgoing(callId, localUserId, to, mediaType, createdAtMillis);
    }

    @Override
    @NotNull
    public JSONObject toJson() {
        return JsonPayloads.of(
                "to", to,
                "mediaType", mediaType
        );
    }
}
