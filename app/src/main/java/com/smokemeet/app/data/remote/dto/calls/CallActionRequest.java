package com.smokemeet.app.data.remote.dto.calls;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Call-scoped command payload used for {@code accept_call}, {@code reject_call},
 * {@code cancel_call}, and {@code end_call}.
 */
public record CallActionRequest(@NotNull UUID callId) {
}
