package com.smokemeet.app.data.remote.dto;

import org.jetbrains.annotations.NotNull;
import org.json.JSONObject;

/**
 * Contract for Socket.IO event payloads that serialize themselves into JSON objects.
 */
public interface SocketPayload {

    /**
     * Serializes this payload into a {@link JSONObject} ready for Socket.IO emission.
     */
    @NotNull
    JSONObject toJson();
}
