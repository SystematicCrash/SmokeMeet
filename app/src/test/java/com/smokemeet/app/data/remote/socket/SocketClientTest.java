package com.smokemeet.app.data.remote.socket;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.smokemeet.app.data.remote.dto.calls.MakeCallRequest;
import com.smokemeet.app.data.remote.dto.signaling.IceCandidate;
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
 * Unit tests for {@link SocketClient} and {@link SocketPayloadConverter}.
 */
public class SocketClientTest {

    private static final UUID USER_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID CALL_ID = UUID.fromString("00000000-0000-4000-8000-000000000002");

    @Test
    public void connectEmitAndDisconnectUseConfiguredServerAndEvents() throws Exception {
        List<FakeSocket> createdSockets = new ArrayList<>();
        SocketClient client = new SocketClient((uri, options) -> {
            FakeSocket fakeSocket = new FakeSocket(uri, options);
            createdSockets.add(fakeSocket);
            return fakeSocket;
        });

        assertFalse(client.isConnected());
        assertThrows(IllegalStateException.class, () -> client.emit("register", null));

        client.connect("http://192.168.1.10:3000");
        assertEquals(1, createdSockets.size());
        FakeSocket socket = createdSockets.get(0);
        assertEquals(URI.create("http://192.168.1.10:3000"), socket.uri);
        assertTrue(client.isConnected());

        // Connecting again to the same active URL reuses the existing socket.
        client.connect("http://192.168.1.10:3000");
        assertEquals(1, createdSockets.size());

        RegisterRequest register = new RegisterRequest(USER_ID, "Alice");
        client.emit("register", register);
        assertEquals(1, socket.emittedEvents.size());
        EmittedEvent emittedRegister = socket.emittedEvents.get(0);
        assertEquals("register", emittedRegister.eventName);
        JSONObject registerJson = (JSONObject) emittedRegister.args[0];
        assertEquals(USER_ID.toString(), registerJson.getString("userId"));
        assertEquals("Alice", registerJson.getString("displayName"));

        Ack ack = args -> {
        };
        MakeCallRequest makeCall = new MakeCallRequest(USER_ID, MediaType.VIDEO);
        client.emit("make_call", makeCall, ack);
        EmittedEvent emittedCall = socket.emittedEvents.get(1);
        assertEquals("make_call", emittedCall.eventName);
        assertEquals(ack, emittedCall.ack);
        JSONObject makeCallJson = (JSONObject) emittedCall.args[0];
        assertEquals(USER_ID.toString(), makeCallJson.getString("to"));
        assertEquals("VIDEO", makeCallJson.getString("mediaType"));

        client.emit("ping_test", Map.of());
        assertEquals(0, ((JSONObject) socket.emittedEvents.get(2).args[0]).length());

        client.emit("custom_ping", null);
        assertEquals(0, socket.emittedEvents.get(3).args.length);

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
    public void payloadConverterSerializesNullableRecordFieldsAndCollections() throws Exception {
        IceCandidate candidate = new IceCandidate(CALL_ID, "candidate:1 1 UDP 123", null, 0);
        JSONObject json = (JSONObject) SocketPayloadConverter.toSocketPayload(candidate);

        assertEquals(CALL_ID.toString(), json.getString("callId"));
        assertEquals("candidate:1 1 UDP 123", json.getString("candidate"));
        assertTrue(json.has("sdpMid"));
        assertTrue(json.isNull("sdpMid"));
        assertEquals(0, json.getInt("sdpMLineIndex"));

        JSONArray array = (JSONArray) SocketPayloadConverter.toSocketPayload(List.of(USER_ID, MediaType.AUDIO));
        assertEquals(USER_ID.toString(), array.getString(0));
        assertEquals("AUDIO", array.getString(1));

        assertNull(SocketPayloadConverter.toSocketPayload(null));
        assertThrows(
                IllegalArgumentException.class,
                () -> SocketPayloadConverter.toSocketPayload(new Object())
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
