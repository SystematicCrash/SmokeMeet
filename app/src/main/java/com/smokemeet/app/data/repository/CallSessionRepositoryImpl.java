package com.smokemeet.app.data.repository;

import com.smokemeet.app.data.local.calls.CallSessionDao;
import com.smokemeet.app.data.local.calls.CallSessionEntityMapper;
import com.smokemeet.app.domain.calls.CallOutcome;
import com.smokemeet.app.domain.calls.CallSession;
import com.smokemeet.app.domain.calls.CallSessionRepository;
import com.smokemeet.app.domain.calls.CallState;
import com.smokemeet.app.domain.calls.MediaType;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Default {@link CallSessionRepository} implementation backed by {@link CallSessionDao}.
 */
@Singleton
public class CallSessionRepositoryImpl implements CallSessionRepository {

    private final CallSessionDao callSessionDao;
    private final CallSessionEntityMapper callSessionEntityMapper;

    @Inject
    public CallSessionRepositoryImpl(
            @NotNull CallSessionDao callSessionDao,
            @NotNull CallSessionEntityMapper callSessionEntityMapper
    ) {
        this.callSessionDao = Objects.requireNonNull(
                callSessionDao,
                "callSessionDao must not be null"
        );
        this.callSessionEntityMapper = Objects.requireNonNull(
                callSessionEntityMapper,
                "callSessionEntityMapper must not be null"
        );
    }

    @Override
    @Nullable
    public CallSession startCall(
            @NotNull UUID callerId,
            @NotNull UUID calleeId,
            @NotNull MediaType mediaType
    ) {
        // TODO: Initiate an outgoing call via the remote signaling server and persist locally.
        return null;
    }

    @Override
    @Nullable
    public CallSession acceptCall(@NotNull UUID callId) {
        // TODO: Send accept_call command to the remote signaling server and update local state.
        return null;
    }

    @Override
    @Nullable
    public CallSession rejectCall(@NotNull UUID callId) {
        // TODO: Send reject_call command to the remote signaling server and update local state.
        return null;
    }

    @Override
    @Nullable
    public CallSession cancelCall(@NotNull UUID callId) {
        // TODO: Send cancel_call command to the remote signaling server and update local state.
        return null;
    }

    @Override
    @Nullable
    public CallSession endCall(@NotNull UUID callId) {
        // TODO: Send end_call command to the remote signaling server and update local state.
        return null;
    }

    @Override
    public void saveCallSession(@NotNull CallSession callSession) {
        callSessionDao.upsert(callSessionEntityMapper.toEntity(callSession));
    }

    @Override
    @Nullable
    public CallSession getCallSessionById(@NotNull UUID callId) {
        return callSessionEntityMapper.toDomain(callSessionDao.findById(callId));
    }

    @Override
    @NotNull
    public List<CallSession> getCallHistory() {
        return callSessionEntityMapper.toDomainList(callSessionDao.findAllHistory());
    }

    @Override
    @NotNull
    public List<CallSession> getCallSessionsByState(@NotNull CallState state) {
        return callSessionEntityMapper.toDomainList(callSessionDao.findByState(state));
    }

    @Override
    @NotNull
    public List<CallSession> getCallSessionsByOutcome(@NotNull CallOutcome outcome) {
        return callSessionEntityMapper.toDomainList(callSessionDao.findByOutcome(outcome));
    }

    @Override
    @NotNull
    public List<CallSession> getCallSessionsByParticipant(@NotNull UUID userId) {
        return callSessionEntityMapper.toDomainList(callSessionDao.findByParticipant(userId));
    }

    @Override
    public void deleteCallSessionById(@NotNull UUID callId) {
        callSessionDao.deleteById(callId);
    }

    @Override
    public void clearCallHistory() {
        callSessionDao.clearHistory();
    }
}
