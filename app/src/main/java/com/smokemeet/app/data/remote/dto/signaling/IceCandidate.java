package com.smokemeet.app.data.remote.dto.signaling;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Relayed WebRTC ICE candidate payload.
 */
public record IceCandidate(
        @NotNull UUID callId,
        @NotNull String candidate,
        @Nullable String sdpMid,
        int sdpMLineIndex
) {

    public static final int MAX_CANDIDATE_LENGTH = 4 * 1024;
}
