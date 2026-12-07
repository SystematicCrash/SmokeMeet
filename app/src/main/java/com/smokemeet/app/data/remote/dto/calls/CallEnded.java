package com.smokemeet.app.data.remote.dto.calls;

import com.smokemeet.app.domain.calls.CallOutcome;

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
