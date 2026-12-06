package com.meetsmoke.app.remote.calls;

import com.meetsmoke.app.domain.calls.CallOutcome;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Server-to-client notification emitted when a call finishes.
 */
public record CallEnded(
        @NotNull UUID callId,
        @NotNull CallOutcome reason
) {
}
