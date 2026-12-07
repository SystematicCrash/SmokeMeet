package com.smokemeet.app.data.remote.dto.signaling;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Relayed WebRTC SDP offer or answer payload.
 */
public record SessionDescription(
        @NotNull UUID callId,
        @NotNull String sdp
) {

    public static final int MAX_SDP_LENGTH = 64 * 1024;
}
