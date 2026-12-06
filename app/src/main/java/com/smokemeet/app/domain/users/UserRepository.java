package com.smokemeet.app.domain.users;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Domain repository contract for managing user presence, registration, and local user cache.
 */
public interface UserRepository {

    /**
     * Registers the local user's presence with the signaling server.
     */
    @Nullable
    User registerUser(@NotNull UUID userId, @NotNull String displayName);

    /**
     * Fetches the latest list of online users from the signaling server.
     */
    @Nullable
    List<User> fetchOnlineUsers();

    /**
     * Persists or updates a user in local storage.
     */
    void saveUser(@NotNull User user);

    /**
     * Persists or updates multiple users in local storage.
     */
    void saveUsers(@NotNull List<User> users);

    /**
     * Finds a cached user by ID, or returns {@code null} if not present.
     */
    @Nullable
    User getUserById(@NotNull UUID userId);

    /**
     * Returns all locally cached users.
     */
    @NotNull
    List<User> getAllUsers();

    /**
     * Returns all locally cached users currently marked online.
     */
    @NotNull
    List<User> getOnlineUsers();

    /**
     * Marks all cached users as offline in local storage.
     */
    void markAllOffline();

    /**
     * Removes a cached user by ID from local storage.
     */
    void deleteUserById(@NotNull UUID userId);

    /**
     * Clears all cached users from local storage.
     */
    void deleteAllUsers();
}
