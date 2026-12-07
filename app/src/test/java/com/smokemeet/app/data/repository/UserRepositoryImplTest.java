package com.smokemeet.app.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import com.smokemeet.app.data.local.users.UserDao;
import com.smokemeet.app.data.local.users.UserEntity;
import com.smokemeet.app.data.local.users.UserEntityMapper;
import com.smokemeet.app.data.remote.dto.JsonPayloads;
import com.smokemeet.app.data.remote.dto.signaling.SignalingErrorCode;
import com.smokemeet.app.data.remote.socket.SocketClient;
import com.smokemeet.app.data.remote.socket.SocketEvent;
import com.smokemeet.app.domain.users.User;
import com.smokemeet.app.domain.users.UserRepository;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;

import io.socket.client.Ack;
import io.socket.client.IO;
import io.socket.client.Manager;
import io.socket.client.Socket;
import io.socket.emitter.Emitter;

/**
 * Unit tests for {@link UserRepositoryImpl}.
 */
public class UserRepositoryImplTest {

    private static final UUID ALICE_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID BOB_ID = UUID.fromString("00000000-0000-4000-8000-000000000002");

    private FakeSocket fakeSocket;
    private SocketClient socketClient;
    private UserRepository repository;

    @Before
    public void setUp() {
        socketClient = new SocketClient((uri, options) -> {
            fakeSocket = new FakeSocket(uri, options);
            return fakeSocket;
        });
        repository = new UserRepositoryImpl(
                new FakeUserDao(),
                UserEntityMapper.INSTANCE,
                socketClient
        );
    }

    @Test
    public void localUserCrudAndPresenceQueriesWorkViaDao() {
        User alice = new User(ALICE_ID, "Alice", true);
        User bob = new User(BOB_ID, "Bob", false);

        repository.saveUser(alice);
        assertEquals(alice, repository.getUserById(ALICE_ID));
        assertNull(repository.getUserById(BOB_ID));

        repository.saveUsers(List.of(alice, bob));
        assertEquals(List.of(alice, bob), repository.getAllUsers());
        assertEquals(List.of(alice), repository.getOnlineUsers());

        repository.markAllOffline();
        assertEquals(List.of(), repository.getOnlineUsers());
        assertEquals(
                List.of(new User(ALICE_ID, "Alice", false), new User(BOB_ID, "Bob", false)),
                repository.getAllUsers()
        );

        repository.deleteUserById(ALICE_ID);
        assertNull(repository.getUserById(ALICE_ID));
        assertEquals(1, repository.getAllUsers().size());

        repository.deleteAllUsers();
        assertEquals(List.of(), repository.getAllUsers());
    }

    @Test
    public void registerUserEmitsRegisterAndCachesOnSuccessAck() throws Exception {
        assertThrows(IllegalStateException.class, () -> repository.registerUser(ALICE_ID, "Alice"));
        assertNull(repository.fetchOnlineUsers());

        socketClient.connect("http://192.168.1.10:3000");
        fakeSocket.ackResponder = (eventName, args) -> new Object[]{JsonPayloads.of("ok", true)};

        User registered = repository.registerUser(ALICE_ID, "  Alice  ");
        assertEquals(new User(ALICE_ID, "Alice", true), registered);
        assertEquals(registered, repository.getUserById(ALICE_ID));
        assertEquals("register", fakeSocket.emittedEvents.get(0).eventName);
        JSONObject payload = (JSONObject) fakeSocket.emittedEvents.get(0).args[0];
        assertEquals(ALICE_ID.toString(), payload.getString("userId"));
        assertEquals("Alice", payload.getString("displayName"));

        fakeSocket.ackResponder = (eventName, args) ->
                new Object[]{JsonPayloads.of("ok", false, "code", SignalingErrorCode.DUPLICATE_USER)};
        assertNull(repository.registerUser(BOB_ID, "Bob"));
        assertNull(repository.getUserById(BOB_ID));
    }

    @Test
    public void usersUpdateAndDisconnectEventsSyncOnlineUsersCache() {
        socketClient.connect("http://192.168.1.10:3000");
        User staleAlice = new User(ALICE_ID, "Alice", true);
        repository.saveUser(staleAlice);

        fakeSocket.dispatchIncoming(
                SocketEvent.USERS_UPDATE,
                JsonPayloads.of("users", List.of(
                        JsonPayloads.of("userId", BOB_ID, "displayName", "Bob", "online", true)
                ))
        );

        assertEquals(List.of(new User(BOB_ID, "Bob", true)), repository.fetchOnlineUsers());
        assertEquals(new User(ALICE_ID, "Alice", false), repository.getUserById(ALICE_ID));

        fakeSocket.dispatchIncoming(SocketEvent.DISCONNECT);
        assertEquals(List.of(), repository.fetchOnlineUsers());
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

    private static final class FakeUserDao implements UserDao {

        private final Map<UUID, UserEntity> store = new LinkedHashMap<>();

        @Override
        public void upsert(@NotNull UserEntity user) {
            store.put(user.getUserId(), new UserEntity(
                    user.getUserId(),
                    user.getDisplayName(),
                    user.isOnline()
            ));
        }

        @Override
        public void upsertAll(@NotNull List<UserEntity> users) {
            for (UserEntity user : users) {
                upsert(user);
            }
        }

        @Override
        @Nullable
        public UserEntity findById(@NotNull UUID userId) {
            return store.get(userId);
        }

        @Override
        @NotNull
        public List<UserEntity> findAll() {
            return store.values().stream()
                    .sorted(Comparator.comparing(UserEntity::getDisplayName))
                    .toList();
        }

        @Override
        @NotNull
        public List<UserEntity> findOnlineUsers() {
            return store.values().stream()
                    .filter(UserEntity::isOnline)
                    .sorted(Comparator.comparing(UserEntity::getDisplayName))
                    .toList();
        }

        @Override
        public void markAllOffline() {
            for (UserEntity entity : store.values()) {
                entity.setOnline(false);
            }
        }

        @Override
        public void deleteById(@NotNull UUID userId) {
            store.remove(userId);
        }

        @Override
        public void deleteAll() {
            store.clear();
        }
    }
}
