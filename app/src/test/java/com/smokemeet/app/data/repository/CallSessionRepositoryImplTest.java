package com.smokemeet.app.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.smokemeet.app.data.local.calls.CallSessionDao;
import com.smokemeet.app.data.local.calls.CallSessionEntity;
import com.smokemeet.app.data.local.calls.CallSessionEntityMapper;
import com.smokemeet.app.data.remote.dto.JsonPayloads;
import com.smokemeet.app.data.remote.dto.signaling.SignalingErrorCode;
import com.smokemeet.app.data.remote.socket.SocketClient;
import com.smokemeet.app.data.remote.socket.SocketEvent;
import com.smokemeet.app.domain.calls.CallDirection;
import com.smokemeet.app.domain.calls.CallOutcome;
import com.smokemeet.app.domain.calls.CallSession;
import com.smokemeet.app.domain.calls.CallSessionRepository;
import com.smokemeet.app.domain.calls.CallState;
import com.smokemeet.app.domain.calls.MediaType;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.Before;
import org.junit.Test;

import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;

import io.socket.client.Ack;
import io.socket.client.IO;
import io.socket.client.Manager;
import io.socket.client.Socket;
import io.socket.emitter.Emitter;

/**
 * Unit tests for {@link CallSessionRepositoryImpl}.
 */
public class CallSessionRepositoryImplTest {

    private static final UUID ALICE_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID BOB_ID = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID CHARLIE_ID = UUID.fromString("00000000-0000-4000-8000-000000000003");
    private static final UUID CALL_1_ID = UUID.fromString("00000000-0000-4000-8000-000000000011");
    private static final UUID CALL_2_ID = UUID.fromString("00000000-0000-4000-8000-000000000012");

    private FakeSocket fakeSocket;
    private SocketClient socketClient;
    private AtomicLong clock;
    private CallSessionRepository repository;

    @Before
    public void setUp() {
        clock = new AtomicLong(1000L);
        socketClient = new SocketClient((uri, options) -> {
            fakeSocket = new FakeSocket(uri, options);
            return fakeSocket;
        });
        repository = new CallSessionRepositoryImpl(
                new FakeCallSessionDao(),
                CallSessionEntityMapper.INSTANCE,
                socketClient,
                clock::get
        );
    }

    @Test
    public void localCallHistoryQueriesAndMutationsWorkViaDao() {
        var endedCall = CallSession.outgoing(
                        CALL_1_ID,
                        ALICE_ID,
                        BOB_ID,
                        MediaType.VIDEO,
                        1000L
                )
                .accept(1500L)
                .end(CallOutcome.ENDED, 5000L);
        var ringingCall = CallSession.incoming(
                CALL_2_ID,
                CHARLIE_ID,
                ALICE_ID,
                MediaType.AUDIO,
                2000L
        );

        repository.saveCallSession(endedCall);
        repository.saveCallSession(ringingCall);

        assertEquals(endedCall, repository.getCallSessionById(CALL_1_ID));
        assertEquals(List.of(ringingCall, endedCall), repository.getCallHistory());
        assertEquals(List.of(ringingCall), repository.getCallSessionsByState(CallState.RINGING));
        assertEquals(List.of(endedCall), repository.getCallSessionsByOutcome(CallOutcome.ENDED));
        assertEquals(List.of(ringingCall, endedCall), repository.getCallSessionsByParticipant(ALICE_ID));
        assertEquals(List.of(endedCall), repository.getCallSessionsByParticipant(BOB_ID));

        repository.deleteCallSessionById(CALL_1_ID);
        assertNull(repository.getCallSessionById(CALL_1_ID));
        assertEquals(List.of(ringingCall), repository.getCallHistory());

        repository.clearCallHistory();
        assertEquals(List.of(), repository.getCallHistory());
    }

    @Test
    public void startAcceptAndEndCallCommandsEmitEventsAndPersistTransitions() {
        socketClient.connect("http://192.168.1.10:3000");
        fakeSocket.ackResponder = (eventName, args) -> {
            if ("make_call".equals(eventName)) {
                return new Object[]{JsonPayloads.of("ok", true, "callId", CALL_1_ID)};
            }
            return new Object[]{JsonPayloads.of("ok", true)};
        };

        CallSession started = repository.startCall(ALICE_ID, BOB_ID, MediaType.VIDEO);
        assertEquals(
                new CallSession(
                        CALL_1_ID,
                        ALICE_ID,
                        BOB_ID,
                        CallDirection.OUTGOING,
                        MediaType.VIDEO,
                        CallState.RINGING,
                        null,
                        1000L,
                        null,
                        null
                ),
                started
        );
        assertEquals(started, repository.getCallSessionById(CALL_1_ID));

        clock.set(2500L);
        CallSession accepted = repository.acceptCall(CALL_1_ID);
        assertEquals(CallState.ACCEPTED, accepted.state());
        assertEquals(Long.valueOf(2500L), accepted.acceptedAtMillis());

        clock.set(7500L);
        CallSession ended = repository.endCall(CALL_1_ID);
        assertEquals(CallState.ENDED, ended.state());
        assertEquals(CallOutcome.ENDED, ended.outcome());
        assertEquals(5000L, ended.durationMillis());
        assertEquals(ended, repository.getCallSessionById(CALL_1_ID));

        assertEquals(
                List.of("make_call", "accept_call", "end_call"),
                fakeSocket.emittedEvents.stream().map(EmittedEvent::eventName).toList()
        );
    }

    @Test
    public void rejectCancelAndFailedAcksHandleTransitionsSafely() {
        socketClient.connect("http://192.168.1.10:3000");
        var incoming = CallSession.incoming(
                CALL_1_ID, BOB_ID, ALICE_ID, MediaType.AUDIO, 1000L
        );
        var outgoing = CallSession.outgoing(
                CALL_2_ID, ALICE_ID, CHARLIE_ID, MediaType.VIDEO, 2000L
        );
        repository.saveCallSession(incoming);
        repository.saveCallSession(outgoing);

        fakeSocket.ackResponder = (eventName, args) ->
                new Object[]{JsonPayloads.of("ok", false, "code", SignalingErrorCode.INVALID_STATE)};
        assertNull(repository.rejectCall(CALL_1_ID));
        assertEquals(CallState.RINGING, repository.getCallSessionById(CALL_1_ID).state());
        assertNull(repository.startCall(ALICE_ID, BOB_ID, MediaType.AUDIO));

        fakeSocket.ackResponder = (eventName, args) -> new Object[]{JsonPayloads.of("ok", true)};
        clock.set(3000L);
        CallSession rejected = repository.rejectCall(CALL_1_ID);
        assertEquals(CallOutcome.REJECTED, rejected.outcome());

        clock.set(4000L);
        CallSession canceled = repository.cancelCall(CALL_2_ID);
        assertEquals(CallOutcome.CANCELED, canceled.outcome());
    }

    @Test
    public void incomingCallAcceptedAndCallEndedEventsUpdateLocalHistory() {
        socketClient.connect("http://192.168.1.10:3000");
        var outgoing = CallSession.outgoing(
                CALL_1_ID, ALICE_ID, BOB_ID, MediaType.VIDEO, 1000L
        );
        repository.saveCallSession(outgoing);

        clock.set(2000L);
        fakeSocket.dispatchIncoming(SocketEvent.CALL_ACCEPTED, JsonPayloads.of("callId", CALL_1_ID));
        CallSession accepted = repository.getCallSessionById(CALL_1_ID);
        assertEquals(CallState.ACCEPTED, accepted.state());
        assertEquals(Long.valueOf(2000L), accepted.acceptedAtMillis());

        clock.set(6000L);
        fakeSocket.dispatchIncoming(
                SocketEvent.CALL_ENDED,
                JsonPayloads.of("callId", CALL_1_ID, "reason", "PEER_DISCONNECTED")
        );
        CallSession ended = repository.getCallSessionById(CALL_1_ID);
        assertEquals(CallState.ENDED, ended.state());
        assertEquals(CallOutcome.PEER_DISCONNECTED, ended.outcome());
        assertEquals(4000L, ended.durationMillis());
    }

    private record EmittedEvent(String eventName, Object[] args) {
    }

    private static final class FakeSocket extends Socket {

        final List<EmittedEvent> emittedEvents = new ArrayList<>();
        BiFunction<String, Object[], Object[]> ackResponder;
        boolean connected;

        FakeSocket(@NotNull URI uri, @NotNull IO.Options options) {
            super(new Manager(uri, options), "/", options);
        }

        @Override
        public Socket connect() {
            connected = true;
            return this;
        }

        @Override
        public Socket disconnect() {
            connected = false;
            return this;
        }

        @Override
        public boolean connected() {
            return connected;
        }

        @Override
        public Emitter emit(String event, Object... args) {
            emittedEvents.add(new EmittedEvent(event, args));
            return this;
        }

        @Override
        public Emitter emit(String event, Object[] args, Ack ack) {
            emittedEvents.add(new EmittedEvent(event, args));
            if (ack != null && ackResponder != null) {
                ack.call(ackResponder.apply(event, args));
            }
            return this;
        }

        void dispatchIncoming(@NotNull SocketEvent event, Object... args) {
            for (Emitter.Listener listener : listeners(event.eventName())) {
                listener.call(args);
            }
        }
    }

    private static final class FakeCallSessionDao implements CallSessionDao {

        private final Map<UUID, CallSessionEntity> store = new LinkedHashMap<>();

        @Override
        public void upsert(@NotNull CallSessionEntity callSession) {
            store.put(callSession.getCallId(), callSession);
        }

        @Override
        @Nullable
        public CallSessionEntity findById(@NotNull UUID callId) {
            return store.get(callId);
        }

        @Override
        @NotNull
        public List<CallSessionEntity> findAllHistory() {
            return store.values().stream()
                    .sorted(Comparator.comparingLong(CallSessionEntity::getCreatedAtMillis).reversed())
                    .toList();
        }

        @Override
        @NotNull
        public List<CallSessionEntity> findByState(@NotNull CallState state) {
            return findAllHistory().stream()
                    .filter(entity -> entity.getState() == state)
                    .toList();
        }

        @Override
        @NotNull
        public List<CallSessionEntity> findByOutcome(@NotNull CallOutcome outcome) {
            return findAllHistory().stream()
                    .filter(entity -> entity.getOutcome() == outcome)
                    .toList();
        }

        @Override
        @NotNull
        public List<CallSessionEntity> findByParticipant(@NotNull UUID userId) {
            return findAllHistory().stream()
                    .filter(entity -> userId.equals(entity.getCallerId())
                            || userId.equals(entity.getCalleeId()))
                    .toList();
        }

        @Override
        public void deleteById(@NotNull UUID callId) {
            store.remove(callId);
        }

        @Override
        public void clearHistory() {
            store.clear();
        }
    }
}
