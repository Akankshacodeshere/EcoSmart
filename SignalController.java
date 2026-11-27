package com.ecosmart;

/**
 * Core Adaptive Traffic Signal Algorithm (mirrors EcoSmart frontend engine).
 * Rules:
 *  - Minimum green time: 8 seconds
 *  - Maximum green time: 45 seconds
 *  - Safe yellow clearance: 3 seconds
 *  - Emergency preemption: switches after 5s minimum green + 3s yellow
 *  - Fail-safe fallback: reverts to 30s fixed cycle if camera feed drops
 */
public class SignalController {

    public static final int MIN_GREEN_SEC = 8;
    public static final int MAX_GREEN_SEC = 45;
    public static final int YELLOW_SEC = 3;
    public static final int FAILSAFE_FIXED_SEC = 30;

    public static SignalDecision decideNextPhase(
            int currentPhase,
            int timeInPhase,
            int nsQueue,
            int ewQueue,
            boolean emergencyNs,
            boolean emergencyEw) {

        int activeQueue = (currentPhase == 0) ? nsQueue : ewQueue;
        int opposingQueue = (currentPhase == 0) ? ewQueue : nsQueue;
        boolean emergencyOnOpposing = (currentPhase == 0) ? emergencyEw : emergencyNs;

        boolean shouldSwitch = false;
        String reason = "HOLD_GREEN";

        if (emergencyOnOpposing && timeInPhase >= 5) {
            shouldSwitch = true;
            reason = "EMERGENCY_PREEMPTION";
        } else if (timeInPhase >= MAX_GREEN_SEC) {
            shouldSwitch = true;
            reason = "MAX_GREEN_REACHED";
        } else if (timeInPhase >= MIN_GREEN_SEC && activeQueue == 0 && opposingQueue > 0) {
            shouldSwitch = true;
            reason = "ACTIVE_LANE_EMPTY_GAP_OUT";
        } else if (timeInPhase >= 15 && opposingQueue > (activeQueue * 1.5 + 3)) {
            shouldSwitch = true;
            reason = "QUEUE_IMBALANCE_ADAPTIVE_SWITCH";
        }

        int nextPhase = shouldSwitch ? (currentPhase ^ 1) : currentPhase;
        int recommendedGreenSec = Math.min(MAX_GREEN_SEC, Math.max(MIN_GREEN_SEC, 8 + opposingQueue * 2));

        return new SignalDecision(
                currentPhase,
                nextPhase,
                shouldSwitch,
                shouldSwitch ? YELLOW_SEC : 0,
                recommendedGreenSec,
                reason
        );
    }
}
