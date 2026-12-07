package com.smokemeet.app.data.remote.socket;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.smokemeet.app.data.remote.dto.JsonPayloads;
import com.smokemeet.app.data.remote.dto.calls.CallActionRequest;
import com.smokemeet.app.data.remote.dto.calls.MakeCallRequest;
import com.smokemeet.app.data.remote.dto.signaling.IceCandidate;
import com.smokemeet.app.data.remote.dto.signaling.SessionDescription;
import com.smokemeet.app.data.remote.dto.users.RegisterRequest;
import com.smokemeet.app.domain.calls.MediaType;

import org.jetbrains.annotations.NotNull;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.socket.client.Ack;
import io.socket.client.IO;
import io.socket.client.Manager;
import io.socket.client.Socket;
import io.socket.emitter.Emitter;

/**
 * Unit tests for {@link SocketClient}, {@link SocketEvent}, and {@link JsonPayloads}.
 */
public class SocketClientTest {

    private static final UUID USER_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID CALL_ID = UUID.fromString("00000000-0000-4000-8000-000000000002");

    @Test
    public void connectEmitListenAndDisconnectUseSocketEventsAndPayloads() throws Exception {
        List<FakeSocket> createdSockets = new ArrayList<>();
        SocketClient client = new SocketClient((uri, options) -> {
            FakeSocket fakeSocket = new FakeSocket(uri, options);
            createdSockets.add(fakeSocket);
            return fakeSocket;
        });

        assertFalse(client.isConnected());
        assertThrows(IllegalStateException.class, () -> client.emit(SocketEvent.REGISTER));

        client.connect("http://192.168.1.10:3000");
        assertEquals(1, createdSockets.size());
        FakeSocket socket = createdSockets.get(0);
        assertEquals(URI.create("http://192.168.1.10:3000"), socket.uri);
        assertTrue(client.isConnected());

        // Connecting again to the same active URL reuses the existing socket.
        client.connect("http://192.168.1.10:3000");
        assertEquals(1, createdSockets.size());

        RegisterRequest register = new RegisterRequest(USER_ID, "Alice");
        client.emit(SocketEvent.REGISTER, register);
        assertEquals(1, socket.emittedEvents.size());
        EmittedEvent emittedRegister = socket.emittedEvents.get(0);
        assertEquals("register", emittedRegister.eventName);
        JSONObject registerJson = (JSONObject) emittedRegister.args[0];
        assertEquals(USER_ID.toString(), registerJson.getString("userId"));
        assertEquals("Alice", registerJson.getString("displayName"));

        Ack ack = args -> {
        };
        MakeCallRequest makeCall = new MakeCallRequest(USER_ID, MediaType.VIDEO);
        client.emit(SocketEvent.MAKE_CALL, makeCall, ack);
        EmittedEvent emittedCall = socket.emittedEvents.get(1);
        assertEquals("make_call", emittedCall.eventName);
        assertEquals(ack, emittedCall.ack);
        JSONObject makeCallJson = (JSONObject) emittedCall.args[0];
        assertEquals(USER_ID.toString(), makeCallJson.getString("to"));
        assertEquals("VIDEO", makeCallJson.getString("mediaType"));

        client.emit(SocketEvent.PING_TEST, JsonPayloads.empty());
        assertEquals("ping_test", socket.emittedEvents.get(2).eventName);
        assertEquals(0, ((JSONObject) socket.emittedEvents.get(2).args[0]).length());

        client.emit(SocketEvent.CONNECT);
        assertEquals(Socket.EVENT_CONNECT, socket.emittedEvents.get(3).eventName);
        assertEquals(0, socket.emittedEvents.get(3).args.length);

        Emitter.Listener listener = args -> {
        };
        client.on(SocketEvent.INCOMING_CALL, listener);
        assertTrue(socket.hasListeners(SocketEvent.INCOMING_CALL.eventName()));
        client.off(SocketEvent.INCOMING_CALL, listener);
        assertFalse(socket.hasListeners(SocketEvent.INCOMING_CALL.eventName()));

        client.on(SocketEvent.USERS_UPDATE, listener);
        client.off(SocketEvent.USERS_UPDATE);
        assertFalse(socket.hasListeners(SocketEvent.USERS_UPDATE.eventName()));

        client.disconnect();
        assertFalse(client.isConnected());
        assertTrue(socket.disconnected);
        assertTrue(socket.listenersCleared);
    }

    @Test
    public void connectValidatesUrlAndReconnectsWhenUrlChanges() {
        List<FakeSocket> createdSockets = new ArrayList<>();
        SocketClient client = new SocketClient((uri, options) -> {
            FakeSocket fakeSocket = new FakeSocket(uri, options);
            createdSockets.add(fakeSocket);
            return fakeSocket;
        });

        assertThrows(IllegalArgumentException.class, () -> client.connect("   "));
        assertThrows(IllegalArgumentException.class, () -> client.connect("not-a-valid-url"));

        client.connect("http://10.0.2.2:3000");
        client.connect("http://10.0.2.3:3000");

        assertEquals(2, createdSockets.size());
        assertTrue(createdSockets.get(0).disconnected);
        assertTrue(createdSockets.get(1).connected);
    }

    @Test
    public void socketPayloadImplementationsAndJsonPayloadsSerializeExpectedJson() throws Exception {
        IceCandidate candidate = new IceCandidate(CALL_ID, "candidate:1 1 UDP 123", null, 0);
        JSONObject candidateJson = candidate.toJson();

        assertEquals(CALL_ID.toString(), candidateJson.getString("callId"));
        assertEquals("candidate:1 1 UDP 123", candidateJson.getString("candidate"));
        assertTrue(candidateJson.has("sdpMid"));
        assertTrue(candidateJson.isNull("sdpMid"));
        assertEquals(0, candidateJson.getInt("sdpMLineIndex"));

        JSONObject actionJson = new CallActionRequest(CALL_ID).toJson();
        assertEquals(CALL_ID.toString(), actionJson.getString("callId"));

        JSONObject sdpJson = new SessionDescription(CALL_ID, "v=0").toJson();
        assertEquals(CALL_ID.toString(), sdpJson.getString("callId"));
        assertEquals("v=0", sdpJson.getString("sdp"));

        JSONObject nestedJson = JsonPayloads.of(
                "tags", List.of(USER_ID, MediaType.AUDIO),
                "meta", Map.of("nested", actionJson)
        );
        JSONArray tags = nestedJson.getJSONArray("tags");
        assertEquals(USER_ID.toString(), tags.getString(0));
        assertEquals("AUDIO", tags.getString(1));
        assertEquals(CALL_ID.toString(),
                nestedJson.getJSONObject("meta").getJSONObject("nested").getString("callId"));

        assertThrows(
                IllegalArgumentException.class,
                () -> JsonPayloads.of("invalid", new Object())
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> JsonPayloads.of("onlyKey")
        );
    }

    private record EmittedEvent(String eventName, Object[] args, Ack ack) {
    }

    private static final class FakeSocket extends Socket {

        final URI uri;
        final List<EmittedEvent> emittedEvents = new ArrayList<>();
        boolean connected;
        boolean disconnected;
        boolean listenersCleared;

        FakeSocket(@NotNull URI uri, @NotNull IO.Options options) {
            super(new Manager(uri, options), "/", options);
            this.uri = uri;
        }

        @Override
        public Socket connect() {
            connected = true;
            return this;
        }

        @Override
        public Socket disconnect() {
            connected = false;
            disconnected = true;
            return this;
        }

        @Override
        public boolean connected() {
            return connected;
        }

        @Override
        public Emitter emit(String event, Object... args) {
            emittedEvents.add(new EmittedEvent(event, args, null));
            return this;
        }

        @Override
        public Emitter emit(String event, Object[] args, Ack ack) {
            emittedEvents.add(new EmittedEvent(event, args, ack));
            return this;
        }

        @Override
        public Emitter off() {
            listenersCleared = true;
            return super.off();
        }
    }
}
