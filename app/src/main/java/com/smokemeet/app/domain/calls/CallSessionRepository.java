package com.smokemeet.app.domain.calls;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Domain repository contract for managing call lifecycle commands and call history persistence.
 */
public interface CallSessionRepository {

    /**
     * Initiates an outgoing call to the target callee via the signaling server.
     */
    @Nullable
    CallSession startCall(
            @NotNull UUID callerId,
            @NotNull UUID calleeId,
            @NotNull MediaType mediaType
    );

    /**
     * Accepts a ringing incoming call via the signaling server.
     */
    @Nullable
    CallSession acceptCall(@NotNull UUID callId);

    /**
     * Rejects a ringing incoming call via the signaling server.
     */
    @Nullable
    CallSession rejectCall(@NotNull UUID callId);

    /**
     * Cancels a ringing outgoing call via the signaling server.
     */
    @Nullable
    CallSession cancelCall(@NotNull UUID callId);

    /**
     * Ends an active call via the signaling server.
     */
    @Nullable
    CallSession endCall(@NotNull UUID callId);

    /**
     * Persists or updates a call session in local history storage.
     */
    void saveCallSession(@NotNull CallSession callSession);

    /**
     * Finds a call session by ID in local storage, or returns {@code null} if not present.
     */
    @Nullable
    CallSession getCallSessionById(@NotNull UUID callId);

    /**
     * Returns all locally stored call history ordered from newest to oldest.
     */
    @NotNull
    List<CallSession> getCallHistory();

    /**
     * Returns locally stored call sessions matching the given {@link CallState}.
     */
    @NotNull
    List<CallSession> getCallSessionsByState(@NotNull CallState state);

    /**
     * Returns locally stored call sessions matching the given {@link CallOutcome}.
     */
    @NotNull
    List<CallSession> getCallSessionsByOutcome(@NotNull CallOutcome outcome);

    /**
     * Returns locally stored call sessions involving the given participant user ID.
     */
    @NotNull
    List<CallSession> getCallSessionsByParticipant(@NotNull UUID userId);

    /**
     * Deletes a call session by ID from local storage.
     */
    void deleteCallSessionById(@NotNull UUID callId);

    /**
     * Clears all call history from local storage.
     */
    void clearCallHistory();
}
