package com.smokemeet.app.data.remote.dto.signaling;

import com.smokemeet.app.data.remote.dto.JsonPayloads;
import com.smokemeet.app.data.remote.dto.SocketPayload;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.json.JSONObject;

import java.util.UUID;

/**
 * Relayed WebRTC ICE candidate payload.
 */
public record IceCandidate(
        @NotNull UUID callId,
        @NotNull String candidate,
        @Nullable String sdpMid,
        int sdpMLineIndex
) implements SocketPayload {

    public static final int MAX_CANDIDATE_LENGTH = 4 * 1024;

    @Override
    @NotNull
    public JSONObject toJson() {
        return JsonPayloads.of(
                "callId", callId,
                "candidate", candidate,
                "sdpMid", sdpMid,
                "sdpMLineIndex", sdpMLineIndex
        );
    }
}
