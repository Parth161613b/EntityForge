package com.eventforge.session;

import java.util.*;

/**
 * Validates session state transitions.
 * <p>
 * Defines the allowed state transitions for the event session lifecycle.
 */
public class SessionStateMachine {

    private static final Map<SessionState, Set<SessionState>> ALLOWED_TRANSITIONS = new HashMap<>();

    static {
        ALLOWED_TRANSITIONS.put(SessionState.CREATED, Set.of(SessionState.VALIDATING, SessionState.CANCELLED, SessionState.FAILED));
        ALLOWED_TRANSITIONS.put(SessionState.VALIDATING, Set.of(SessionState.PREPARING, SessionState.CANCELLED, SessionState.FAILED));
        ALLOWED_TRANSITIONS.put(SessionState.PREPARING, Set.of(SessionState.RUNNING, SessionState.CANCELLED, SessionState.FAILED));
        ALLOWED_TRANSITIONS.put(SessionState.RUNNING, Set.of(SessionState.COMPLETING, SessionState.CANCELLED, SessionState.FAILED, SessionState.INTERMISSION));
        ALLOWED_TRANSITIONS.put(SessionState.INTERMISSION, Set.of(SessionState.RUNNING, SessionState.COMPLETING, SessionState.CANCELLED, SessionState.FAILED));
        ALLOWED_TRANSITIONS.put(SessionState.COMPLETING, Set.of(SessionState.COMPLETED, SessionState.FAILED));
        ALLOWED_TRANSITIONS.put(SessionState.COMPLETED, Set.of());
        ALLOWED_TRANSITIONS.put(SessionState.CANCELLED, Set.of());
        ALLOWED_TRANSITIONS.put(SessionState.FAILED, Set.of(SessionState.RECOVERY_PENDING));
        ALLOWED_TRANSITIONS.put(SessionState.RECOVERY_PENDING, Set.of(SessionState.CREATED, SessionState.CANCELLED, SessionState.FAILED));
    }

    /**
     * Checks whether a transition from current to next state is valid.
     */
    public boolean isValidTransition(SessionState current, SessionState next) {
        Set<SessionState> allowed = ALLOWED_TRANSITIONS.get(current);
        return allowed != null && allowed.contains(next);
    }

    /**
     * Throws IllegalStateException if the transition is invalid.
     */
    public void requireValidTransition(SessionState current, SessionState next) {
        if (!isValidTransition(current, next)) {
            throw new IllegalStateException(
                    "Invalid session state transition: " + current + " -> " + next
            );
        }
    }
}