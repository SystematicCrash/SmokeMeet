package com.smokemeet.app.data.remote.dto.calls;

import com.smokemeet.app.data.remote.dto.JsonPayloads;
import com.smokemeet.app.data.remote.dto.SocketPayload;

import org.jetbrains.annotations.NotNull;
import org.json.JSONObject;

import java.util.UUID;

/**
 * Call-scoped command payload used for {@code accept_call}, {@code reject_call},
 * {@code cancel_call}, and {@code end_call}.
 */
public record CallActionRequest(@NotNull UUID callId) implements SocketPayload {

    @Override
    @NotNull
    public JSONObject toJson() {
        return JsonPayloads.of("callId", callId);
    }
}
