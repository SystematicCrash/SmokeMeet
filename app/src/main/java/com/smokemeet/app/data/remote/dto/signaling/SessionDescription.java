package com.smokemeet.app.data.remote.dto.signaling;

import com.smokemeet.app.data.remote.dto.JsonPayloads;
import com.smokemeet.app.data.remote.dto.SocketPayload;

import org.jetbrains.annotations.NotNull;
import org.json.JSONObject;

import java.util.UUID;

/**
 * Relayed WebRTC SDP offer or answer payload.
 */
public record SessionDescription(
        @NotNull UUID callId,
        @NotNull String sdp
) implements SocketPayload {

    public static final int MAX_SDP_LENGTH = 64 * 1024;

    @Override
    @NotNull
    public JSONObject toJson() {
        return JsonPayloads.of(
                "callId", callId,
                "sdp", sdp
        );
    }
}
