package com.smokemeet.app.data.remote.dto;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.smokemeet.app.domain.calls.CallDirection;
import com.smokemeet.app.domain.calls.CallOutcome;
import com.smokemeet.app.domain.calls.CallSession;
import com.smokemeet.app.domain.calls.CallState;
import com.smokemeet.app.domain.calls.MediaType;
import com.smokemeet.app.domain.users.User;
import com.smokemeet.app.data.remote.dto.calls.CallAccepted;
import com.smokemeet.app.data.remote.dto.calls.CallActionRequest;
import com.smokemeet.app.data.remote.dto.calls.CallEnded;
import com.smokemeet.app.data.remote.dto.calls.IncomingCall;
import com.smokemeet.app.data.remote.dto.calls.MakeCallRequest;
import com.smokemeet.app.data.remote.dto.health.HealthStatus;
import com.smokemeet.app.data.remote.dto.signaling.IceCandidate;
import com.smokemeet.app.data.remote.dto.signaling.SessionDescription;
import com.smokemeet.app.data.remote.dto.signaling.SignalingAck;
import com.smokemeet.app.data.remote.dto.signaling.SignalingErrorCode;
import com.smokemeet.app.data.remote.dto.users.RegisterRequest;
import com.smokemeet.app.data.remote.dto.users.UserDto;
import com.smokemeet.app.data.remote.dto.users.UsersUpdate;

import java.util.List;
import java.util.UUID;

import org.junit.Test;

/**
 * Unit tests for SmokeMeet remote wire DTO records and domain mapping.
 */
public class RemoteDtosTest {

    private static final UUID ALICE_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID BOB_ID = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID CALL_ID = UUID.fromString("00000000-0000-4000-8000-000000000003");

    @Test
    public void userDtosMapToDomainAndExposeFields() {
        RegisterRequest register = new RegisterRequest(ALICE_ID, "Alice");
        UserDto userDto = new UserDto(ALICE_ID, "Alice", true);
        UsersUpdate update = new UsersUpdate(List.of(userDto));

        assertEquals(ALICE_ID, register.userId());
        assertEquals("Alice", register.displayName());
        assertEquals(50, RegisterRequest.MAX_DISPLAY_NAME_LENGTH);
        assertEquals(userDto, update.users().get(0));
        assertEquals(List.of(new User(ALICE_ID, "Alice", true)), update.toDomain());
    }

    @Test
    public void callDtosMapToDomainSessionsAndOutcomes() {
        MakeCallRequest makeCall = new MakeCallRequest(BOB_ID, MediaType.AUDIO);
        CallSession outgoing = makeCall.toDomain(CALL_ID, ALICE_ID, 1000L);
        assertEquals(CallDirection.OUTGOING, outgoing.direction());
        assertEquals(ALICE_ID, outgoing.callerId());
        assertEquals(BOB_ID, outgoing.calleeId());
        assertEquals(CallState.RINGING, outgoing.state());

        IncomingCall incomingDto = new IncomingCall(CALL_ID, ALICE_ID, MediaType.VIDEO);
        CallSession incoming = incomingDto.toDomain(BOB_ID, 1200L);
        assertEquals(CallDirection.INCOMING, incoming.direction());
        assertEquals(ALICE_ID, incoming.callerId());
        assertEquals(BOB_ID, incoming.calleeId());
    }

    @Test
    public void signalingDtosAndAckFactoriesStoreExpectedValues() {
        CallActionRequest action = new CallActionRequest(CALL_ID);
        CallAccepted accepted = new CallAccepted(CALL_ID);
        CallEnded ended = new CallEnded(CALL_ID, CallOutcome.ENDED);
        SessionDescription offer = new SessionDescription(CALL_ID, "v=0\r\no=- 0 0 IN IP4 127.0.0.1");
        IceCandidate candidate = new IceCandidate(CALL_ID, "candidate:1 1 UDP 2122252543", null, 0);
        HealthStatus okHealth = new HealthStatus("OK");
        HealthStatus downHealth = new HealthStatus("DOWN");

        assertEquals(CALL_ID, action.callId());
        assertEquals(CALL_ID, accepted.callId());
        assertEquals(CallOutcome.ENDED, ended.reason());
        assertEquals(CALL_ID, offer.callId());
        assertNull(candidate.sdpMid());
        assertEquals(0, candidate.sdpMLineIndex());
        assertTrue(okHealth.isHealthy());
        assertFalse(downHealth.isHealthy());

        SignalingAck okAck = SignalingAck.success();
        assertTrue(okAck.ok());
        assertNull(okAck.code());
        assertNull(okAck.callId());

        SignalingAck makeCallAck = SignalingAck.success(CALL_ID);
        assertTrue(makeCallAck.ok());
        assertNull(makeCallAck.code());
        assertEquals(CALL_ID, makeCallAck.callId());

        SignalingAck failAck = SignalingAck.failure(SignalingErrorCode.USER_BUSY);
        assertFalse(failAck.ok());
        assertEquals(SignalingErrorCode.USER_BUSY, failAck.code());
        assertNull(failAck.callId());
    }
}
