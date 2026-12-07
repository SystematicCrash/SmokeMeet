package com.smokemeet.app.data.repository;

import com.smokemeet.app.data.local.calls.CallSessionDao;
import com.smokemeet.app.data.local.calls.CallSessionEntityMapper;
import com.smokemeet.app.data.remote.dto.calls.CallActionRequest;
import com.smokemeet.app.data.remote.dto.calls.MakeCallRequest;
import com.smokemeet.app.data.remote.dto.signaling.SignalingAck;
import com.smokemeet.app.data.remote.socket.SocketClient;
import com.smokemeet.app.data.remote.socket.SocketEvent;
import com.smokemeet.app.data.remote.socket.SocketJsonParser;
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
import java.util.function.LongSupplier;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Default {@link CallSessionRepository} implementation backed by {@link CallSessionDao}
 * and {@link SocketClient}.
 */
@Singleton
public class CallSessionRepositoryImpl implements CallSessionRepository {

    private final CallSessionDao callSessionDao;
    private final CallSessionEntityMapper callSessionEntityMapper;
    private final SocketClient socketClient;
    private final LongSupplier currentTimeMillis;

    @Inject
    public CallSessionRepositoryImpl(
            @NotNull CallSessionDao callSessionDao,
            @NotNull CallSessionEntityMapper callSessionEntityMapper,
            @NotNull SocketClient socketClient
    ) {
        this(callSessionDao, callSessionEntityMapper, socketClient, System::currentTimeMillis);
    }

    public CallSessionRepositoryImpl(
            @NotNull CallSessionDao callSessionDao,
            @NotNull CallSessionEntityMapper callSessionEntityMapper,
            @NotNull SocketClient socketClient,
            @NotNull LongSupplier currentTimeMillis
    ) {
        this.callSessionDao = Objects.requireNonNull(callSessionDao, "callSessionDao must not be null");
        this.callSessionEntityMapper = Objects.requireNonNull(
                callSessionEntityMapper, "callSessionEntityMapper must not be null"
        );
        this.socketClient = Objects.requireNonNull(socketClient, "socketClient must not be null");
        this.currentTimeMillis = Objects.requireNonNull(
                currentTimeMillis, "currentTimeMillis must not be null"
        );
        registerSocketListeners();
    }

    @Override
    @Nullable
    public CallSession startCall(@NotNull UUID callerId, @NotNull UUID calleeId, @NotNull MediaType mediaType) {
        SignalingAck ack = socketClient.emitForAck(
                SocketEvent.MAKE_CALL, new MakeCallRequest(calleeId, mediaType)
        );
        if (!ack.ok() || ack.callId() == null) {
            return null;
        }
        var outgoing = CallSession.outgoing(
                ack.callId(),
                callerId,
                calleeId,
                mediaType,
                currentTimeMillis.getAsLong()
        );
        saveCallSession(outgoing);
        return outgoing;
    }

    @Override
    @Nullable
    public CallSession acceptCall(@NotNull UUID callId) {
        SignalingAck ack = socketClient.emitForAck(
                SocketEvent.ACCEPT_CALL, new CallActionRequest(callId)
        );
        if (!ack.ok()) {
            return null;
        }
        return acceptLocally(callId);
    }

    @Override
    @Nullable
    public CallSession rejectCall(@NotNull UUID callId) {
        return finishCall(callId, SocketEvent.REJECT_CALL, CallOutcome.REJECTED);
    }

    @Override
    @Nullable
    public CallSession cancelCall(@NotNull UUID callId) {
        return finishCall(callId, SocketEvent.CANCEL_CALL, CallOutcome.CANCELED);
    }

    @Override
    @Nullable
    public CallSession endCall(@NotNull UUID callId) {
        return finishCall(callId, SocketEvent.END_CALL, CallOutcome.ENDED);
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

    @Nullable
    private CallSession finishCall(@NotNull UUID callId, @NotNull SocketEvent event, @NotNull CallOutcome outcome) {
        SignalingAck ack = socketClient.emitForAck(event, new CallActionRequest(callId));
        if (!ack.ok()) {
            return null;
        }
        return endLocally(callId, outcome);
    }

    @Nullable
    private CallSession acceptLocally(@NotNull UUID callId) {
        CallSession existing = getCallSessionById(callId);
        if (existing == null || existing.state() != CallState.RINGING) {
            return existing;
        }
        var accepted = existing.accept(currentTimeMillis.getAsLong());
        saveCallSession(accepted);
        return accepted;
    }

    @Nullable
    private CallSession endLocally(@NotNull UUID callId, @NotNull CallOutcome outcome) {
        CallSession existing = getCallSessionById(callId);
        if (existing == null || existing.state() == CallState.ENDED) {
            return existing;
        }
        var ended = existing.end(outcome, currentTimeMillis.getAsLong());
        saveCallSession(ended);
        return ended;
    }

    private void registerSocketListeners() {
        socketClient.on(SocketEvent.CALL_ACCEPTED, args -> {
            var accepted = SocketJsonParser.parseCallAccepted(args);
            if (accepted != null) {
                acceptLocally(accepted.callId());
            }
        });
        socketClient.on(SocketEvent.CALL_ENDED, args -> {
            var ended = SocketJsonParser.parseCallEnded(args);
            if (ended != null) {
                endLocally(ended.callId(), ended.reason());
            }
        });
    }
}
