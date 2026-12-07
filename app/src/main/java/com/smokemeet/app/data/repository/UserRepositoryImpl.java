package com.smokemeet.app.data.repository;

import com.smokemeet.app.data.local.users.UserDao;
import com.smokemeet.app.data.local.users.UserEntityMapper;
import com.smokemeet.app.data.remote.dto.signaling.SignalingAck;
import com.smokemeet.app.data.remote.dto.users.RegisterRequest;
import com.smokemeet.app.data.remote.socket.SocketClient;
import com.smokemeet.app.data.remote.socket.SocketEvent;
import com.smokemeet.app.data.remote.socket.SocketJsonParser;
import com.smokemeet.app.domain.users.User;
import com.smokemeet.app.domain.users.UserRepository;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Default {@link UserRepository} implementation backed by {@link UserDao} and {@link SocketClient}.
 */
@Singleton
public class UserRepositoryImpl implements UserRepository {

    private final UserDao userDao;
    private final UserEntityMapper userEntityMapper;
    private final SocketClient socketClient;

    @Inject
    public UserRepositoryImpl(
            @NotNull UserDao userDao,
            @NotNull UserEntityMapper userEntityMapper,
            @NotNull SocketClient socketClient
    ) {
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
        this.userEntityMapper = Objects.requireNonNull(
                userEntityMapper, "userEntityMapper must not be null"
        );
        this.socketClient = Objects.requireNonNull(socketClient, "socketClient must not be null");
        registerSocketListeners();
    }

    @Override
    @Nullable
    public User registerUser(@NotNull UUID userId, @NotNull String displayName) {
        var normalizedName = Objects.requireNonNull(
                displayName, "displayName must not be null"
        ).trim();
        SignalingAck ack = socketClient.emitForAck(
                SocketEvent.REGISTER, new RegisterRequest(userId, normalizedName)
        );
        if (!ack.ok()) {
            return null;
        }
        var registeredUser = new User(userId, normalizedName, true);
        saveUser(registeredUser);
        return registeredUser;
    }

    @Override
    @Nullable
    public List<User> fetchOnlineUsers() {
        if (!socketClient.isConnected()) {
            return null;
        }
        return getOnlineUsers();
    }

    @Override
    public void saveUser(@NotNull User user) {
        userDao.upsert(userEntityMapper.toEntity(user));
    }

    @Override
    public void saveUsers(@NotNull List<User> users) {
        userDao.upsertAll(userEntityMapper.toEntityList(users));
    }

    @Override
    @Nullable
    public User getUserById(@NotNull UUID userId) {
        return userEntityMapper.toDomain(userDao.findById(userId));
    }

    @Override
    @NotNull
    public List<User> getAllUsers() {
        return userEntityMapper.toDomainList(userDao.findAll());
    }

    @Override
    @NotNull
    public List<User> getOnlineUsers() {
        return userEntityMapper.toDomainList(userDao.findOnlineUsers());
    }

    @Override
    public void markAllOffline() {
        userDao.markAllOffline();
    }

    @Override
    public void deleteUserById(@NotNull UUID userId) {
        userDao.deleteById(userId);
    }

    @Override
    public void deleteAllUsers() {
        userDao.deleteAll();
    }

    private void registerSocketListeners() {
        socketClient.on(SocketEvent.USERS_UPDATE, args -> {
            var update = SocketJsonParser.parseUsersUpdate(args);
            if (update == null) {
                return;
            }
            userDao.markAllOffline();
            saveUsers(update.toDomain());
        });
        socketClient.on(SocketEvent.DISCONNECT, args -> userDao.markAllOffline());
    }
}
