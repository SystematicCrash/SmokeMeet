package com.smokemeet.app.data.remote.dto.calls;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Server-to-caller notification emitted when the callee accepts a call.
 */
public record CallAccepted(@NotNull UUID callId) {
}
