package com.smokemeet.app.data.remote.dto;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Helper for building {@link JSONObject} and {@link SocketPayload} instances across DTOs.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class JsonPayloads {

    private static final SocketPayload EMPTY = JSONObject::new;

    /**
     * Returns a {@link SocketPayload} representing an empty JSON object ({@code {}}).
     */
    @NotNull
    public static SocketPayload empty() {
        return EMPTY;
    }

    /**
     * Builds a {@link JSONObject} from alternating key/value pairs, preserving {@link JSONObject#NULL}
     * for {@code null} values.
     */
    @NotNull
    public static JSONObject of(@NotNull Object... keyValues) {
        if (keyValues.length % 2 != 0) {
            throw new IllegalArgumentException("keyValues must contain an even number of arguments");
        }
        JSONObject json = new JSONObject();
        for (int i = 0; i < keyValues.length; i += 2) {
            if (!(keyValues[i] instanceof String key)) {
                throw new IllegalArgumentException("Field key at index " + i + " must be a String");
            }
            putField(json, key, keyValues[i + 1]);
        }
        return json;
    }

    private static void putField(
            @NotNull JSONObject json,
            @NotNull String key,
            @Nullable Object rawValue
    ) {
        try {
            json.put(key, toJsonValue(rawValue));
        } catch (JSONException e) {
            throw new IllegalArgumentException("Failed to serialize field '" + key + "'", e);
        }
    }

    @NotNull
    private static Object toJsonValue(@Nullable Object value) {
        // Preserve explicit JSON null for nullable fields such as IceCandidate.sdpMid.
        if (value == null) {
            return JSONObject.NULL;
        }
        if (value instanceof JSONObject
                || value instanceof JSONArray
                || value instanceof String
                || value instanceof Number
                || value instanceof Boolean) {
            return value;
        }
        if (value instanceof UUID || value instanceof Enum<?>) {
            return value.toString();
        }
        if (value instanceof SocketPayload payload) {
            return payload.toJson();
        }
        if (value instanceof Map<?, ?> map) {
            return mapToJsonObject(map);
        }
        if (value instanceof Collection<?> collection) {
            return collectionToJsonArray(collection);
        }
        throw new IllegalArgumentException(
                "Unsupported JSON payload field type: " + value.getClass().getName()
        );
    }

    @NotNull
    private static JSONObject mapToJsonObject(@NotNull Map<?, ?> map) {
        JSONObject json = new JSONObject();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (entry.getKey() == null) {
                throw new IllegalArgumentException("Payload map keys must not be null");
            }
            putField(json, String.valueOf(entry.getKey()), entry.getValue());
        }
        return json;
    }

    @NotNull
    private static JSONArray collectionToJsonArray(@NotNull Collection<?> collection) {
        JSONArray array = new JSONArray();
        for (Object item : collection) {
            array.put(toJsonValue(item));
        }
        return array;
    }
}
