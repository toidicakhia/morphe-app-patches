package me.toidicakhia.extension.locket.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.Set;

import org.junit.jupiter.api.Test;

class LocketSendGateTest {
    @Test
    void retakeKeepsOnlyRecipientsStillAvailable() {
        assertEquals(Set.of("still-friends"), LocketRetake.validSelection(
                Set.of("still-friends", "removed"), Set.of("still-friends", "new-friend")));
    }
    @Test
    void everyoneRequiresConfirmationEvenBelowTheThreshold() {
        assertTrue(LocketSendGate.confirmationRequired(true, 1, 5));
        assertTrue(LocketSendGate.confirmationRequired(false, 5, 5));
        assertFalse(LocketSendGate.confirmationRequired(false, 4, 5));
    }

    @Test
    void cancelledActionCannotSendFromAnOldTimer() {
        AtomicInteger sends = new AtomicInteger();
        LocketSendGate.Pending pending = new LocketSendGate.Pending(sends::incrementAndGet);
        pending.cancel();
        pending.send();
        assertEquals(0, sends.get());
    }

    @Test
    void sendNowAndTimeoutDispatchOnlyOnce() {
        AtomicInteger sends = new AtomicInteger();
        LocketSendGate.Pending pending = new LocketSendGate.Pending(sends::incrementAndGet);
        pending.send();
        pending.send();
        assertEquals(1, sends.get());
    }
}
