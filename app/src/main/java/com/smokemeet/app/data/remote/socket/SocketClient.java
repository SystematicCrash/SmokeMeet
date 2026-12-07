package com.smokemeet.app.data.remote.socket;

import com.smokemeet.app.data.remote.dto.SocketPayload;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.json.JSONObject;

import java.net.URI;
import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

import io.socket.client.Ack;
import io.socket.client.IO;
import io.socket.client.Socket;
import io.socket.emitter.Emitter;

/**
 * Socket.IO client wrapper responsible for connecting to a signaling server and emitting events.
 */
@Singleton
public class SocketClient {

    /**
     * Factory abstraction allowing tests to supply a fake or stub {@link Socket}.
     */
    @FunctionalInterface
    public interface SocketFactory {
        @NotNull
        Socket create(@NotNull URI uri, @NotNull IO.Options options);
    }

    private final SocketFactory socketFactory;
    private Socket socket;
    private URI connectedUri;

    @Inject
    public SocketClient() {
        this(IO::socket);
    }

    public SocketClient(@NotNull SocketFactory socketFactory) {
        this.socketFactory = Objects.requireNonNull(socketFactory, "socketFactory must not be null");
    }

    /**
     * Connects to the given Socket.IO server URL using default options.
     */
    public synchronized void connect(@NotNull String serverUrl) {
        connect(serverUrl, defaultOptions());
    }

    /**
     * Connects to the given Socket.IO server URL with explicit {@link IO.Options}.
     */
    public synchronized void connect(@NotNull String serverUrl, @NotNull IO.Options options) {
        URI targetUri = parseServerUri(serverUrl);
        Objects.requireNonNull(options, "options must not be null");

        if (socket != null && targetUri.equals(connectedUri) && socket.connected()) {
            return;
        }

        disconnect();
        socket = socketFactory.create(targetUri, options);
        connectedUri = targetUri;
        socket.connect();
    }

    /**
     * Disconnects and detaches listeners from the current Socket.IO connection, if any.
     */
    public synchronized void disconnect() {
        if (socket != null) {
            socket.off();
            socket.disconnect();
            socket = null;
        }
        connectedUri = null;
    }

    /**
     * Returns whether a Socket.IO connection is currently active.
     */
    public synchronized boolean isConnected() {
        return socket != null && socket.connected();
    }

    /**
     * Emits an event without a payload to the connected server.
     */
    public void emit(@NotNull SocketEvent event) {
        emit(event, null, null);
    }

    /**
     * Emits an event with the given {@link SocketPayload} to the connected server.
     */
    public void emit(@NotNull SocketEvent event, @Nullable SocketPayload payload) {
        emit(event, payload, null);
    }

    /**
     * Emits an event with the given {@link SocketPayload} and optional acknowledgement callback.
     */
    public void emit(
            @NotNull SocketEvent event,
            @Nullable SocketPayload payload,
            @Nullable Ack ack
    ) {
        Objects.requireNonNull(event, "event must not be null");
        Socket activeSocket = requireSocket();
        String eventName = event.eventName();

        if (payload == null) {
            if (ack != null) {
                activeSocket.emit(eventName, new Object[0], ack);
            } else {
                activeSocket.emit(eventName);
            }
            return;
        }

        JSONObject jsonPayload = Objects.requireNonNull(
                payload.toJson(),
                "payload.toJson() must not return null"
        );
        if (ack != null) {
            activeSocket.emit(eventName, new Object[]{jsonPayload}, ack);
        } else {
            activeSocket.emit(eventName, jsonPayload);
        }
    }

    /**
     * Registers a listener for the given {@link SocketEvent} on the active socket.
     */
    public void on(@NotNull SocketEvent event, @NotNull Emitter.Listener listener) {
        Objects.requireNonNull(event, "event must not be null");
        Objects.requireNonNull(listener, "listener must not be null");
        requireSocket().on(event.eventName(), listener);
    }

    /**
     * Removes all listeners for the given {@link SocketEvent} on the active socket.
     */
    public void off(@NotNull SocketEvent event) {
        Objects.requireNonNull(event, "event must not be null");
        requireSocket().off(event.eventName());
    }

    /**
     * Removes a specific listener for the given {@link SocketEvent} on the active socket.
     */
    public void off(@NotNull SocketEvent event, @NotNull Emitter.Listener listener) {
        Objects.requireNonNull(event, "event must not be null");
        Objects.requireNonNull(listener, "listener must not be null");
        requireSocket().off(event.eventName(), listener);
    }

    @NotNull
    private synchronized Socket requireSocket() {
        if (socket == null) {
            throw new IllegalStateException("Socket is not initialized. Call connect() first.");
        }
        return socket;
    }

    @NotNull
    private static IO.Options defaultOptions() {
        IO.Options options = new IO.Options();
        options.forceNew = true;
        options.reconnection = true;
        return options;
    }

    @NotNull
    private static URI parseServerUri(@NotNull String serverUrl) {
        Objects.requireNonNull(serverUrl, "serverUrl must not be null");
        String normalizedUrl = serverUrl.trim();
        if (normalizedUrl.isEmpty()) {
            throw new IllegalArgumentException("serverUrl must not be blank");
        }
        URI uri = URI.create(normalizedUrl);
        if (uri.getScheme() == null || uri.getHost() == null) {
            throw new IllegalArgumentException("Invalid Socket.IO server URL: " + serverUrl);
        }
        return uri;
    }
}
