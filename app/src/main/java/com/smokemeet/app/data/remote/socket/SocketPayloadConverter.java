package com.smokemeet.app.data.remote.socket;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.lang.reflect.RecordComponent;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Converts Java DTO records, collections, and primitives into {@code org.json} payloads
 * suitable for {@code io.socket.client.Socket#emit}.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class SocketPayloadConverter {

    @Nullable
    static Object toSocketPayload(@Nullable Object value) {
        if (value == null) {
            return null;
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
        if (value instanceof Map<?, ?> map) {
            return mapToJsonObject(map);
        }
        if (value instanceof Collection<?> collection) {
            return collectionToJsonArray(collection);
        }
        if (value.getClass().isRecord()) {
            return recordToJsonObject(value);
        }
        throw new IllegalArgumentException(
                "Unsupported Socket.IO request type: " + value.getClass().getName()
        );
    }

    @NotNull
    private static JSONObject recordToJsonObject(@NotNull Object record) {
        JSONObject json = new JSONObject();
        for (RecordComponent component : record.getClass().getRecordComponents()) {
            try {
                Object rawValue = component.getAccessor().invoke(record);
                json.put(component.getName(), toJsonFieldValue(rawValue));
            } catch (ReflectiveOperationException | JSONException e) {
                throw new IllegalArgumentException(
                        "Failed to serialize record component '" + component.getName() + "'",
                        e
                );
            }
        }
        return json;
    }

    @NotNull
    private static JSONObject mapToJsonObject(@NotNull Map<?, ?> map) {
        JSONObject json = new JSONObject();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            if (entry.getKey() == null) {
                throw new IllegalArgumentException("Socket payload map keys must not be null");
            }
            try {
                json.put(String.valueOf(entry.getKey()), toJsonFieldValue(entry.getValue()));
            } catch (JSONException e) {
                throw new IllegalArgumentException(
                        "Failed to serialize map key '" + entry.getKey() + "'",
                        e
                );
            }
        }
        return json;
    }

    @NotNull
    private static JSONArray collectionToJsonArray(@NotNull Collection<?> collection) {
        JSONArray array = new JSONArray();
        for (Object item : collection) {
            array.put(toJsonFieldValue(item));
        }
        return array;
    }

    @NotNull
    private static Object toJsonFieldValue(@Nullable Object value) {
        // Preserve explicit JSON null for nullable fields such as IceCandidate.sdpMid.
        return value == null ? JSONObject.NULL : toSocketPayload(value);
    }
}
