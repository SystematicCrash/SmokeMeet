package com.smokemeet.app.data.remote.socket;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
     * Emits an event with the given request payload to the connected server.
     */
    public void emit(@NotNull String eventName, @Nullable Object request) {
        emit(eventName, request, null);
    }

    /**
     * Emits an event with the given request payload and optional acknowledgement callback.
     */
    public void emit(@NotNull String eventName, @Nullable Object request, @Nullable Ack ack) {
        String normalizedEvent = requireNonBlank(eventName, "eventName");
        Socket activeSocket = requireSocket();
        Object payload = SocketPayloadConverter.toSocketPayload(request);

        if (payload == null) {
            if (ack != null) {
                activeSocket.emit(normalizedEvent, new Object[0], ack);
            } else {
                activeSocket.emit(normalizedEvent);
            }
            return;
        }

        if (ack != null) {
            activeSocket.emit(normalizedEvent, new Object[]{payload}, ack);
        } else {
            activeSocket.emit(normalizedEvent, payload);
        }
    }

    /**
     * Registers a listener for the given server event on the active socket.
     */
    public void on(@NotNull String eventName, @NotNull Emitter.Listener listener) {
        String normalizedEvent = requireNonBlank(eventName, "eventName");
        Objects.requireNonNull(listener, "listener must not be null");
        requireSocket().on(normalizedEvent, listener);
    }

    /**
     * Removes all listeners for the given server event on the active socket.
     */
    public void off(@NotNull String eventName) {
        String normalizedEvent = requireNonBlank(eventName, "eventName");
        requireSocket().off(normalizedEvent);
    }

    /**
     * Removes a specific listener for the given server event on the active socket.
     */
    public void off(@NotNull String eventName, @NotNull Emitter.Listener listener) {
        String normalizedEvent = requireNonBlank(eventName, "eventName");
        Objects.requireNonNull(listener, "listener must not be null");
        requireSocket().off(normalizedEvent, listener);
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
        String normalizedUrl = requireNonBlank(serverUrl, "serverUrl");
        URI uri = URI.create(normalizedUrl);
        if (uri.getScheme() == null || uri.getHost() == null) {
            throw new IllegalArgumentException("Invalid Socket.IO server URL: " + serverUrl);
        }
        return uri;
    }

    @NotNull
    private static String requireNonBlank(@NotNull String value, @NotNull String fieldName) {
        Objects.requireNonNull(value, fieldName + " must not be null");
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        return trimmed;
    }
}
