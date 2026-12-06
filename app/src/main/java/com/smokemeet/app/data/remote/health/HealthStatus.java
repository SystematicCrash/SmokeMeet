package com.smokemeet.app.data.remote.health;

import org.jetbrains.annotations.NotNull;

/**
 * Response model returned by the signaling server's health endpoint.
 */
public record HealthStatus(@NotNull String status) {

    public static final String STATUS_OK = "OK";

    public boolean isHealthy() {
        return STATUS_OK.equals(status);
    }
}
