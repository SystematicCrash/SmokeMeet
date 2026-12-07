package com.smokemeet.app.data.remote.dto.signaling;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Socket.IO acknowledgement returned by client-to-server signaling commands.
 */
public record SignalingAck(
        boolean ok,
        @Nullable SignalingErrorCode code,
        @Nullable UUID callId
) {

    @NotNull
    public static SignalingAck success() {
        return new SignalingAck(true, null, null);
    }

    @NotNull
    public static SignalingAck success(@NotNull UUID callId) {
        return new SignalingAck(true, null, callId);
    }

    @NotNull
    public static SignalingAck failure(@NotNull SignalingErrorCode code) {
        return new SignalingAck(false, code, null);
    }
}
