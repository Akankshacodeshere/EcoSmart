package com.ecosmart;

public class SignalDecision {
    private final int currentPhase;
    private final int nextPhase;
    private final boolean triggerYellowTransition;
    private final int yellowDurationSec;
    private final int recommendedGreenSec;
    private final String reason;

    public SignalDecision(int currentPhase, int nextPhase, boolean triggerYellowTransition,
                          int yellowDurationSec, int recommendedGreenSec, String reason) {
        this.currentPhase = currentPhase;
        this.nextPhase = nextPhase;
        this.triggerYellowTransition = triggerYellowTransition;
        this.yellowDurationSec = yellowDurationSec;
        this.recommendedGreenSec = recommendedGreenSec;
        this.reason = reason;
    }

    public String toJson() {
        return String.format(
            "{\"currentPhase\":%d,\"nextPhase\":%d,\"triggerYellowTransition\":%b,\"yellowDurationSec\":%d,\"recommendedGreenSec\":%d,\"reason\":\"%s\"}",
            currentPhase, nextPhase, triggerYellowTransition, yellowDurationSec, recommendedGreenSec, reason
        );
    }
}
