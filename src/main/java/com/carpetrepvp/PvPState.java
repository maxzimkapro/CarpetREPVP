package com.carpetrepvp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class PvPState {
    public int critStage = 0;
    public int maceStage = 0;
    public int breachStage = 0;
    public int lungeStage = 0;
    public int cobwebStage = 0;
    public int pearlStage = 0;
    public int healStage = 0;
    public int healTargetSlot = -1;
    public int axeReturnTicks = 0;
    public int savedSlot = 0;
    public int windStage = 0;
    public float savedYaw = 0f;
    public float savedPitch = 0f;
    public int cartStage = 0;
    public int shieldTicks = 0;

    public boolean autoAxe = false;
    public boolean wTap = false;
    public int wTapTicks = 0;
    public boolean strafe = false;
    public int strafeDir = 1;
    public int strafeSwitchTicks = 0;

    public UUID aimTargetUuid = null;
    public int aimPauseTicks = 0;
    public double lastY = Double.NaN;

    public String activeMoveDir = null;
    public int activeMoveTicks = 0;
    public String activeLookDir = null;
    public int activeLookTicks = 0;
    public int sneakTicks = 0;
    public String avoidBlockId = null;
    public int avoidTicks = 0;

    public String runningFuncName = null;
    public int funcPc = 0;
    public int funcWaitTicks = 0;
    public final List<LoopFrame> loopStack = new ArrayList<>();
    public final Map<String, Integer> vars = new HashMap<>();

    public static class LoopFrame {
        public int startPc;
        public int remaining;
        public String untilCondition;
        public boolean isWhile;

        public LoopFrame(int startPc, int remaining, String untilCondition, boolean isWhile) {
            this.startPc = startPc;
            this.remaining = remaining;
            this.untilCondition = untilCondition;
            this.isWhile = isWhile;
        }
    }
}
