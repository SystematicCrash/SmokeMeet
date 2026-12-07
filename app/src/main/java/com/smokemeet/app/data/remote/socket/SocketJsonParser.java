package com.smokemeet.app.data.remote.socket;

import com.smokemeet.app.data.remote.dto.calls.CallAccepted;
import com.smokemeet.app.data.remote.dto.calls.CallEnded;
import com.smokemeet.app.data.remote.dto.calls.IncomingCall;
import com.smokemeet.app.data.remote.dto.signaling.IceCandidate;
import com.smokemeet.app.data.remote.dto.signaling.SessionDescription;
import com.smokemeet.app.data.remote.dto.signaling.SignalingAck;
import com.smokemeet.app.data.remote.dto.signaling.SignalingErrorCode;
import com.smokemeet.app.data.remote.dto.users.UserDto;
import com.smokemeet.app.data.remote.dto.users.UsersUpdate;
import com.smokemeet.app.domain.calls.CallOutcome;
import com.smokemeet.app.domain.calls.MediaType;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Parses Socket.IO JSON payloads and acknowledgements into typed remote DTOs.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class SocketJsonParser {

    /**
     * Parses a Socket.IO acknowledgement callback argument list into a {@link SignalingAck}.
     */
    @NotNull
    public static SignalingAck parseSignalingAck(@Nullable Object... args) {
        JSONObject json = firstJsonObject(args);
        if (json == null || !json.has("ok")) {
            return SignalingAck.failure(SignalingErrorCode.INVALID_PAYLOAD);
        }

        boolean ok = json.optBoolean("ok", false);
        SignalingErrorCode errorCode = parseOptionalEnum(json, "code", SignalingErrorCode.class);
        UUID callId = parseOptionalUuid(json, "callId");

        if (ok) {
            return callId != null ? SignalingAck.success(callId) : SignalingAck.success();
        }
        return SignalingAck.failure(
                errorCode != null ? errorCode : SignalingErrorCode.INVALID_PAYLOAD
        );
    }

    /**
     * Parses a {@code users_update} event argument list into a {@link UsersUpdate}.
     */
    @Nullable
    public static UsersUpdate parseUsersUpdate(@Nullable Object... args) {
        JSONObject json = firstJsonObject(args);
        if (json == null) {
            return null;
        }
        JSONArray usersArray = json.optJSONArray("users");
        if (usersArray == null) {
            return null;
        }
        List<UserDto> users = new ArrayList<>(usersArray.length());
        for (int i = 0; i < usersArray.length(); i++) {
            JSONObject item = usersArray.optJSONObject(i);
            if (item == null) {
                return null;
            }
            UUID userId = parseOptionalUuid(item, "userId");
            String displayName = parseRequiredString(item, "displayName");
            if (userId == null || displayName == null || !item.has("online")) {
                return null;
            }
            users.add(new UserDto(userId, displayName, item.optBoolean("online")));
        }
        return new UsersUpdate(users);
    }

    /**
     * Parses an {@code incoming_call} event argument list into an {@link IncomingCall}.
     */
    @Nullable
    public static IncomingCall parseIncomingCall(@Nullable Object... args) {
        JSONObject json = firstJsonObject(args);
        if (json == null) {
            return null;
        }
        UUID callId = parseOptionalUuid(json, "callId");
        UUID from = parseOptionalUuid(json, "from");
        MediaType mediaType = parseOptionalEnum(json, "mediaType", MediaType.class);
        if (callId == null || from == null || mediaType == null) {
            return null;
        }
        return new IncomingCall(callId, from, mediaType);
    }

    /**
     * Parses a {@code call_accepted} event argument list into a {@link CallAccepted}.
     */
    @Nullable
    public static CallAccepted parseCallAccepted(@Nullable Object... args) {
        JSONObject json = firstJsonObject(args);
        if (json == null) {
            return null;
        }
        UUID callId = parseOptionalUuid(json, "callId");
        return callId != null ? new CallAccepted(callId) : null;
    }

    /**
     * Parses a {@code call_ended} event argument list into a {@link CallEnded}.
     */
    @Nullable
    public static CallEnded parseCallEnded(@Nullable Object... args) {
        JSONObject json = firstJsonObject(args);
        if (json == null) {
            return null;
        }
        UUID callId = parseOptionalUuid(json, "callId");
        CallOutcome reason = parseOptionalEnum(json, "reason", CallOutcome.class);
        if (callId == null || reason == null) {
            return null;
        }
        return new CallEnded(callId, reason);
    }

    /**
     * Parses an {@code offer} or {@code answer} event argument list into a {@link SessionDescription}.
     */
    @Nullable
    public static SessionDescription parseSessionDescription(@Nullable Object... args) {
        JSONObject json = firstJsonObject(args);
        if (json == null) {
            return null;
        }
        UUID callId = parseOptionalUuid(json, "callId");
        String sdp = parseRequiredString(json, "sdp");
        if (callId == null || sdp == null) {
            return null;
        }
        return new SessionDescription(callId, sdp);
    }

    /**
     * Parses an {@code ice_candidate} event argument list into an {@link IceCandidate}.
     */
    @Nullable
    public static IceCandidate parseIceCandidate(@Nullable Object... args) {
        JSONObject json = firstJsonObject(args);
        if (json == null || !json.has("sdpMLineIndex")) {
            return null;
        }
        UUID callId = parseOptionalUuid(json, "callId");
        String candidate = parseRequiredString(json, "candidate");
        if (callId == null || candidate == null) {
            return null;
        }
        String sdpMid = json.isNull("sdpMid") ? null : json.optString("sdpMid", null);
        int sdpMLineIndex;
        try {
            sdpMLineIndex = json.getInt("sdpMLineIndex");
        } catch (JSONException e) {
            return null;
        }
        return new IceCandidate(callId, candidate, sdpMid, sdpMLineIndex);
    }

    @Nullable
    private static JSONObject firstJsonObject(@Nullable Object... args) {
        if (args == null || args.length == 0) {
            return null;
        }
        Object first = args[0];
        if (first instanceof JSONObject json) {
            return json;
        }
        if (first instanceof String rawJson) {
            try {
                return new JSONObject(rawJson);
            } catch (JSONException ignored) {
                return null;
            }
        }
        return null;
    }

    @Nullable
    private static UUID parseOptionalUuid(@NotNull JSONObject json, @NotNull String key) {
        String value = parseRequiredString(json, key);
        if (value == null) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    @Nullable
    private static <E extends Enum<E>> E parseOptionalEnum(@NotNull JSONObject json, @NotNull String key, @NotNull Class<E> enumClass) {
        String value = parseRequiredString(json, key);
        if (value == null) {
            return null;
        }
        try {
            return Enum.valueOf(enumClass, value);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    @Nullable
    private static String parseRequiredString(@NotNull JSONObject json, @NotNull String key) {
        if (!json.has(key) || json.isNull(key)) {
            return null;
        }
        try {
            return json.getString(key);
        } catch (JSONException ignored) {
            return null;
        }
    }
}
