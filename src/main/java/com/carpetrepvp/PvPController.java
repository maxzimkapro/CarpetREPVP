package com.carpetrepvp;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PvPController {
    private static final Map<UUID, PvPState> STATES = new ConcurrentHashMap<>();

    public static PvPState getState(ServerPlayerEntity bot) {
        return STATES.computeIfAbsent(bot.getUuid(), k -> new PvPState());
    }

    public static int predictMaceHit(ServerPlayerEntity bot) {
        if (findItem(bot, Items.MACE) == -1 && !bot.getMainHandStack().isOf(Items.MACE)) return 0;
        Entity target = findNearestTarget(bot, 6.5);
        if (target == null) return 0;

        if (!bot.isOnGround() && bot.getVelocity().y < -0.08 && bot.fallDistance > 1.5 && bot.squaredDistanceTo(target) <= 20.25) {
            return 1;
        }

        double simY = bot.getY();
        double simVy = bot.getVelocity().y;
        double simFall = bot.fallDistance;
        for (int t = 1; t <= 5; t++) {
            simVy = (simVy - 0.08) * 0.98;
            simY += simVy;
            if (simVy < 0) simFall += (-simVy);
            double dx = bot.getX() - target.getX();
            double dy = simY - target.getY();
            double dz = bot.getZ() - target.getZ();
            if (simFall > 1.5 && (dx * dx + dy * dy + dz * dz) <= 20.25 && simY >= target.getY() - 0.5) {
                return 2;
            }
        }
        return 0;
    }

    public static void runCustomFunction(ServerPlayerEntity bot, String funcName) {
        FunctionManager.load();
        if (!FunctionManager.FUNCTIONS.containsKey(funcName)) return;
        FunctionManager.sortStepsByY(funcName);
        PvPState s = getState(bot);
        s.maceStage = 0;
        s.windStage = 0;
        s.critStage = 0;
        s.breachStage = 0;
        s.lungeStage = 0;
        s.runningFuncName = funcName;
        s.funcPc = 0;
        s.funcWaitTicks = 0;
        s.loopStack.clear();
        PvPConfig.log(bot, "runfunc " + funcName);
        tickVisualFunction(bot, s);
    }

    public static void startCrit(ServerPlayerEntity bot) {
        PvPState s = getState(bot);
        if (bot.isOnGround()) {
            bot.jump();
            s.critStage = 1;
            PvPConfig.log(bot, "crit");
        }
    }

    public static void startMaceAttack(ServerPlayerEntity bot) {
        PvPState s = getState(bot);
        int maceSlot = findItem(bot, Items.MACE);
        if (maceSlot == -1) return;

        if (bot.isOnGround()) {
            int wcSlot = findItem(bot, Items.WIND_CHARGE);
            if (wcSlot == -1) {
                PvPConfig.log(bot, "maceattack blocked (no wind_charge)");
                return;
            }
            startWindCharge(bot);
            s.maceStage = 1;
            PvPConfig.log(bot, "maceattack wind launch");
        } else {
            bot.getInventory().setSelectedSlot(maceSlot);
            s.maceStage = 1;
            PvPConfig.log(bot, "maceattack aerial");
        }
    }

    public static void startBreachSwap(ServerPlayerEntity bot) {
        PvPState s = getState(bot);
        if (findItem(bot, Items.MACE) == -1) return;
        s.savedSlot = bot.getInventory().getSelectedSlot();
        if (bot.isOnGround()) bot.jump();
        s.breachStage = 1;
        PvPConfig.log(bot, "breachswap crit");
    }

    public static void startLungeSwap(ServerPlayerEntity bot) {
        PvPState s = getState(bot);
        int spearSlot = findSpear(bot);
        if (spearSlot == -1) return;
        s.savedSlot = bot.getInventory().getSelectedSlot();
        bot.getInventory().setSelectedSlot(spearSlot);
        s.lungeStage = 1;
        PvPConfig.log(bot, "lungeswap");
    }

    public static void startWindCharge(ServerPlayerEntity bot) {
        PvPState s = getState(bot);
        int wcSlot = findItem(bot, Items.WIND_CHARGE);
        if (wcSlot == -1) return;
        s.savedSlot = bot.getInventory().getSelectedSlot();
        s.savedYaw = bot.getYaw();
        s.savedPitch = bot.getPitch();
        s.aimPauseTicks = Math.max(s.aimPauseTicks, 4);
        bot.getInventory().setSelectedSlot(wcSlot);
        bot.setPitch(90.0f);
        s.windStage = 1;
        PvPConfig.log(bot, "windcharge");
    }

    public static void startCart(ServerPlayerEntity bot) {
        PvPState s = getState(bot);
        s.savedSlot = bot.getInventory().getSelectedSlot();
        s.aimPauseTicks = Math.max(s.aimPauseTicks, 9);
        s.cartStage = 1;
        PvPConfig.log(bot, "cart");
    }

    public static void startCobweb(ServerPlayerEntity bot) {
        PvPState s = getState(bot);
        int webSlot = findItem(bot, Items.COBWEB);
        if (webSlot == -1) return;
        s.savedSlot = bot.getInventory().getSelectedSlot();
        s.aimPauseTicks = Math.max(s.aimPauseTicks, 3);
        bot.getInventory().setSelectedSlot(webSlot);
        s.cobwebStage = 1;
        PvPConfig.log(bot, "cobweb");
    }

    public static void startPearlBack(ServerPlayerEntity bot) {
        PvPState s = getState(bot);
        int pearlSlot = findItem(bot, Items.ENDER_PEARL);
        if (pearlSlot == -1) return;
        s.savedSlot = bot.getInventory().getSelectedSlot();
        s.aimPauseTicks = Math.max(s.aimPauseTicks, 4);
        bot.getInventory().setSelectedSlot(pearlSlot);
        bot.setYaw(MathHelper.wrapDegrees(bot.getYaw() + 180.0f));
        bot.setPitch(-32.0f);
        s.pearlStage = 1;
        PvPConfig.log(bot, "pearlback");
    }

    public static void startHeal(ServerPlayerEntity bot, String type) {
        PvPState s = getState(bot);
        int slot = findPotionSlot(bot, type);
        if (slot == -1) return;
        s.savedSlot = bot.getInventory().getSelectedSlot();
        s.healTargetSlot = slot;
        bot.getInventory().setSelectedSlot(slot);
        if (type.startsWith("splash")) {
            s.savedYaw = bot.getYaw();
            s.savedPitch = bot.getPitch();
            s.aimPauseTicks = Math.max(s.aimPauseTicks, 4);
            bot.setPitch(90.0f);
            s.healStage = 1;
        } else {
            bot.setCurrentHand(Hand.MAIN_HAND);
            s.healStage = 10;
        }
        PvPConfig.log(bot, "heal " + type);
    }

    public static void holdShield(ServerPlayerEntity bot, int ticks) {
        PvPState s = getState(bot);
        ItemStack off = bot.getOffHandStack();
        ItemStack main = bot.getMainHandStack();
        if (off.isOf(Items.SHIELD) && !bot.getItemCooldownManager().isCoolingDown(off)) {
            s.shieldTicks = ticks;
            bot.setCurrentHand(Hand.OFF_HAND);
        } else if (main.isOf(Items.SHIELD) && !bot.getItemCooldownManager().isCoolingDown(main)) {
            s.shieldTicks = ticks;
            bot.setCurrentHand(Hand.MAIN_HAND);
        }
    }

    public static void releaseShield(ServerPlayerEntity bot) {
        PvPState s = getState(bot);
        s.shieldTicks = 0;
        if (bot.isUsingItem() && bot.getActiveItem().isOf(Items.SHIELD)) {
            bot.stopUsingItem();
        }
    }
    public static void tick(ServerPlayerEntity bot) {
        PvPState s = getState(bot);
        if (!(bot.getEntityWorld() instanceof ServerWorld sw)) return;

        double curY = bot.getY();
        if (!Double.isNaN(s.lastY)) {
            if (!bot.isOnGround() && curY < s.lastY) {
                bot.fallDistance += (float) (s.lastY - curY);
            } else if (bot.isOnGround()) {
                bot.fallDistance = 0f;
            }
        }
        s.lastY = curY;

        if (s.aimPauseTicks > 0) s.aimPauseTicks--;
        if (s.aimTargetUuid != null && s.aimPauseTicks == 0 && s.activeLookTicks == 0) {
            Entity target = sw.getEntity(s.aimTargetUuid);
            if (target != null && target.isAlive()) {
                lookAtBoxSmooth(bot, target.getBoundingBox(), PvPConfig.aimlockSmoothness);
            }
        }

        tickTimedActions(bot, sw, s);
        tickVisualFunction(bot, s);

        if (s.shieldTicks > 0) {
            ItemStack off = bot.getOffHandStack();
            if (off.isOf(Items.SHIELD) && bot.getItemCooldownManager().isCoolingDown(off)) {
                s.shieldTicks = 0;
                bot.stopUsingItem();
            } else {
                s.shieldTicks--;
                if (!bot.isUsingItem() && off.isOf(Items.SHIELD)) {
                    bot.setCurrentHand(Hand.OFF_HAND);
                }
                if (s.shieldTicks == 0) releaseShield(bot);
            }
        }

        if (s.wTapTicks > 0) {
            s.wTapTicks--;
            if (s.wTapTicks == 0) bot.setSprinting(true);
        }

        if (s.strafe) {
            s.strafeSwitchTicks++;
            if (s.strafeSwitchTicks >= 25) {
                s.strafeDir = -s.strafeDir;
                s.strafeSwitchTicks = 0;
            }
            bot.sidewaysSpeed = s.strafeDir * 0.98f;
        }

        if (s.axeReturnTicks > 0) {
            s.axeReturnTicks--;
            if (s.axeReturnTicks == 0 && PvPConfig.autoReturnSlot) {
                bot.getInventory().setSelectedSlot(s.savedSlot);
            }
        }
        if (s.autoAxe && s.axeReturnTicks == 0 && s.breachStage == 0 && s.maceStage == 0 && s.lungeStage == 0) {
            Entity target = findNearestTarget(bot, 3.6);
            if (target instanceof LivingEntity le && le.isBlocking()) {
                int axeSlot = findAxe(bot);
                if (axeSlot != -1) {
                    s.savedSlot = bot.getInventory().getSelectedSlot();
                    bot.getInventory().setSelectedSlot(axeSlot);
                    bot.attack(le);
                    bot.swingHand(Hand.MAIN_HAND, true);
                    s.axeReturnTicks = 2;
                }
            }
        }

        if (s.breachStage == 1) {
            if (!bot.isOnGround() && bot.getVelocity().y < -0.05 && bot.fallDistance > 0.08) {
                int maceSlot = findItem(bot, Items.MACE);
                Entity target = findNearestTarget(bot, 4.2);
                if (maceSlot != -1 && target != null) {
                    bot.getInventory().setSelectedSlot(maceSlot);
                    boolean wasSprinting = bot.isSprinting();
                    bot.setSprinting(false);
                    bot.attack(target);
                    bot.swingHand(Hand.MAIN_HAND, true);
                    bot.setSprinting(wasSprinting);
                }
                s.breachStage = 2;
            } else if (bot.isOnGround() && bot.getVelocity().y <= 0) {
                s.breachStage = 0;
            }
        } else if (s.breachStage == 2) {
            if (PvPConfig.autoReturnSlot) bot.getInventory().setSelectedSlot(s.savedSlot);
            s.breachStage = 0;
        }

        if (s.lungeStage == 1) {
            s.lungeStage = 2;
        } else if (s.lungeStage == 2) {
            Entity target = findNearestTarget(bot, 5.2);
            boolean wasSprinting = bot.isSprinting();
            bot.setSprinting(true);
            if (target != null) bot.attack(target);
            bot.swingHand(Hand.MAIN_HAND, true);
            bot.setSprinting(wasSprinting);
            s.lungeStage = 3;
        } else if (s.lungeStage == 3) {
            if (PvPConfig.autoReturnSlot) bot.getInventory().setSelectedSlot(s.savedSlot);
            s.lungeStage = 0;
        }

        if (s.windStage == 1) {
            bot.interactionManager.interactItem(bot, sw, bot.getMainHandStack(), Hand.MAIN_HAND);
            s.windStage = 2;
        } else if (s.windStage == 2) {
            bot.setYaw(s.savedYaw);
            bot.setPitch(s.savedPitch);
            if (s.maceStage == 1) {
                int maceSlot = findItem(bot, Items.MACE);
                if (maceSlot != -1) bot.getInventory().setSelectedSlot(maceSlot);
            } else if (PvPConfig.autoReturnSlot) {
                bot.getInventory().setSelectedSlot(s.savedSlot);
            }
            s.windStage = 0;
        }

        if (s.cobwebStage == 1) {
            Entity target = findNearestTarget(bot, 4.5);
            if (target != null) {
                BlockPos pos = target.getBlockPos();
                lookAtVec(bot, Vec3d.ofCenter(pos.down()));
                BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(pos.down()), Direction.UP, pos.down(), false);
                bot.interactionManager.interactBlock(bot, sw, bot.getMainHandStack(), Hand.MAIN_HAND, hit);
            }
            s.cobwebStage = 2;
        } else if (s.cobwebStage == 2) {
            if (PvPConfig.autoReturnSlot) bot.getInventory().setSelectedSlot(s.savedSlot);
            s.cobwebStage = 0;
        }

        if (s.pearlStage == 1) {
            bot.interactionManager.interactItem(bot, sw, bot.getMainHandStack(), Hand.MAIN_HAND);
            s.pearlStage = 2;
        } else if (s.pearlStage == 2) {
            if (PvPConfig.autoReturnSlot) bot.getInventory().setSelectedSlot(s.savedSlot);
            s.pearlStage = 0;
        }

        if (s.healStage == 1) {
            bot.interactionManager.interactItem(bot, sw, bot.getMainHandStack(), Hand.MAIN_HAND);
            s.healStage = 2;
        } else if (s.healStage == 2) {
            bot.setYaw(s.savedYaw);
            bot.setPitch(s.savedPitch);
            if (PvPConfig.autoReturnSlot) bot.getInventory().setSelectedSlot(s.savedSlot);
            s.healStage = 0;
        } else if (s.healStage >= 10) {
            s.healStage++;
            if (!bot.isUsingItem()) {
                if (PvPConfig.autoReturnSlot) bot.getInventory().setSelectedSlot(s.savedSlot);
                s.healStage = 0;
            }
        }

        if (s.critStage == 1) {
            if (!bot.isOnGround() && bot.getVelocity().y < -0.05 && bot.fallDistance > 0.08) {
                Entity target = findNearestTarget(bot, 3.6);
                if (target != null) {
                    boolean wasSprinting = bot.isSprinting();
                    bot.setSprinting(false);
                    bot.attack(target);
                    bot.swingHand(Hand.MAIN_HAND, true);
                    bot.setSprinting(wasSprinting);
                    if (s.wTap) { bot.setSprinting(false); s.wTapTicks = 2; }
                }
                s.critStage = 0;
            } else if (bot.isOnGround() && bot.getVelocity().y <= 0) {
                s.critStage = 0;
            }
        }

        if (s.maceStage == 1) {
            if (!bot.isOnGround() && bot.getVelocity().y < -0.1 && bot.fallDistance > 1.5) {
                Entity target = findNearestTarget(bot, 4.5);
                if (target != null && bot.getY() - target.getY() <= 3.6) {
                    int maceSlot = findItem(bot, Items.MACE);
                    if (maceSlot != -1) bot.getInventory().setSelectedSlot(maceSlot);
                    bot.setSprinting(false);
                    bot.attack(target);
                    bot.swingHand(Hand.MAIN_HAND, true);
                    s.maceStage = 0;
                }
            } else if (bot.isOnGround() && bot.getVelocity().y <= 0) {
                s.maceStage = 0;
            }
        }

        if (s.cartStage > 0) {
            Entity target = findNearestTarget(bot, 6.0);
            if (target == null) {
                s.cartStage = 0;
                return;
            }
            BlockPos placePos = target.getBlockPos().offset(bot.getHorizontalFacing().getOpposite());
            if (s.cartStage == 1) {
                int railSlot = findRail(bot);
                if (railSlot != -1) {
                    bot.getInventory().setSelectedSlot(railSlot);
                    lookAtVec(bot, Vec3d.ofCenter(placePos.down()));
                    BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(placePos.down()), Direction.UP, placePos.down(), false);
                    bot.interactionManager.interactBlock(bot, sw, bot.getMainHandStack(), Hand.MAIN_HAND, hit);
                }
                s.cartStage = 2;
            } else if (s.cartStage == 2) {
                int cartSlot = findItem(bot, Items.TNT_MINECART);
                if (cartSlot != -1) {
                    bot.getInventory().setSelectedSlot(cartSlot);
                    lookAtVec(bot, Vec3d.ofCenter(placePos));
                    BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(placePos), Direction.UP, placePos, false);
                    bot.interactionManager.interactBlock(bot, sw, bot.getMainHandStack(), Hand.MAIN_HAND, hit);
                }
                s.cartStage = 3;
            } else if (s.cartStage == 3) {
                int bowSlot = findItem(bot, Items.BOW);
                if (bowSlot != -1) {
                    bot.getInventory().setSelectedSlot(bowSlot);
                    lookAtVec(bot, Vec3d.ofCenter(placePos).add(0, 0.65, 0));
                    bot.setPitch(bot.getPitch() - 7.5f);
                    bot.setCurrentHand(Hand.MAIN_HAND);
                }
                s.cartStage = 4;
            } else if (s.cartStage >= 4 && s.cartStage < 7) {
                s.cartStage++;
            } else if (s.cartStage == 7) {
                bot.stopUsingItem();
                if (PvPConfig.autoReturnSlot) bot.getInventory().setSelectedSlot(s.savedSlot);
                s.cartStage = 0;
            }
        }
    }

    private static void tickTimedActions(ServerPlayerEntity bot, ServerWorld sw, PvPState s) {
        if (s.activeMoveTicks > 0 && s.activeMoveDir != null) {
            s.activeMoveTicks--;
            switch (s.activeMoveDir) {
                case "FORWARD" -> bot.forwardSpeed = 0.98f;
                case "BACKWARD" -> bot.forwardSpeed = -0.98f;
                case "LEFT" -> bot.sidewaysSpeed = 0.98f;
                case "RIGHT" -> bot.sidewaysSpeed = -0.98f;
            }
            if (s.activeMoveTicks == 0) s.activeMoveDir = null;
        }
        if (s.activeLookTicks > 0 && s.activeLookDir != null) {
            s.activeLookTicks--;
            applyLookDirection(bot, s.activeLookDir);
            if (s.activeLookTicks == 0) s.activeLookDir = null;
        }
        if (s.sneakTicks > 0) {
            s.sneakTicks--;
            bot.setSneaking(true);
            if (s.sneakTicks == 0) bot.setSneaking(false);
        }
        if (s.avoidTicks > 0 && s.avoidBlockId != null) {
            s.avoidTicks--;
            float rad = bot.getYaw() * ((float) Math.PI / 180f);
            double fx = -Math.sin(rad);
            double fz = Math.cos(rad);
            BlockPos front = BlockPos.ofFloored(bot.getX() + fx * 1.3, bot.getY(), bot.getZ() + fz * 1.3);
            String id = Registries.BLOCK.getId(sw.getBlockState(front).getBlock()).getPath();
            if (id.contains(s.avoidBlockId)) {
                bot.sidewaysSpeed = 0.98f;
            }
            if (s.avoidTicks == 0) s.avoidBlockId = null;
        }
    }

    private static void tickVisualFunction(ServerPlayerEntity bot, PvPState s) {
        if (s.runningFuncName == null) return;
        List<FunctionManager.FuncStep> steps = FunctionManager.FUNCTIONS.get(s.runningFuncName);
        if (steps == null || steps.isEmpty()) {
            s.runningFuncName = null;
            return;
        }
        if (s.funcWaitTicks > 0) {
            s.funcWaitTicks--;
            return;
        }

        int guard = 0;
        while (s.funcPc < steps.size() && guard++ < 40) {
            FunctionManager.FuncStep step = steps.get(s.funcPc);
            switch (step.type) {
                case "END_FUNC" -> {
                    s.runningFuncName = null;
                    s.loopStack.clear();
                    return;
                }
                case "WAIT" -> {
                    s.funcWaitTicks = Math.max(1, step.ticks);
                    s.funcPc++;
                    return;
                }
                case "SET_VAR" -> {
                    s.vars.put(step.arg, step.ticks);
                    s.funcPc++;
                }
                case "ADD_VAR" -> {
                    s.vars.put(step.arg, s.vars.getOrDefault(step.arg, 0) + step.ticks);
                    s.funcPc++;
                }
                case "IF_VAR" -> {
                    int val = s.vars.getOrDefault(step.arg, 0);
                    if (val < step.ticks) {
                        s.funcPc = findMatchingEnd(steps, s.funcPc) + 1;
                    } else {
                        s.funcPc++;
                    }
                }
                case "REPEAT" -> {
                    s.loopStack.add(new PvPState.LoopFrame(s.funcPc + 1, Math.max(1, step.ticks) - 1, null, false));
                    s.funcPc++;
                }
                case "REPEAT_FOREVER" -> {
                    s.loopStack.add(new PvPState.LoopFrame(s.funcPc + 1, Integer.MAX_VALUE, null, false));
                    s.funcPc++;
                    s.funcWaitTicks = 1;
                    return;
                }
                case "REPEAT_UNTIL" -> {
                    if (checkCondition(bot, step.arg)) {
                        s.funcPc = findMatchingEnd(steps, s.funcPc) + 1;
                    } else {
                        s.loopStack.add(new PvPState.LoopFrame(s.funcPc + 1, Integer.MAX_VALUE, step.arg, false));
                        s.funcPc++;
                    }
                }
                case "WHILE" -> {
                    if (!checkCondition(bot, step.arg)) {
                        s.funcPc = findMatchingEnd(steps, s.funcPc) + 1;
                    } else {
                        s.loopStack.add(new PvPState.LoopFrame(s.funcPc + 1, Integer.MAX_VALUE, step.arg, true));
                        s.funcPc++;
                    }
                }
                case "IF_DIST" -> {
                    double maxD = parseDouble(step.arg, 4.0);
                    Entity t = findNearestTarget(bot, maxD);
                    if (t == null) {
                        s.funcPc = findMatchingEnd(steps, s.funcPc) + 1;
                    } else {
                        s.funcPc++;
                    }
                }
                case "BREAK_LOOP" -> {
                    if (!s.loopStack.isEmpty()) {
                        PvPState.LoopFrame frame = s.loopStack.remove(s.loopStack.size() - 1);
                        s.funcPc = findMatchingEnd(steps, frame.startPc - 1) + 1;
                    } else {
                        s.funcPc++;
                    }
                }
                case "END_BLOCK" -> {
                    if (!s.loopStack.isEmpty()) {
                        PvPState.LoopFrame top = s.loopStack.get(s.loopStack.size() - 1);
                        if (top.untilCondition != null) {
                            boolean cond = checkCondition(bot, top.untilCondition);
                            boolean keepLoop = top.isWhile ? cond : !cond;
                            if (keepLoop) {
                                s.funcPc = top.startPc;
                                s.funcWaitTicks = 1;
                                return;
                            } else {
                                s.loopStack.remove(s.loopStack.size() - 1);
                                s.funcPc++;
                            }
                        } else if (top.remaining > 0) {
                            if (top.remaining != Integer.MAX_VALUE) top.remaining--;
                            s.funcPc = top.startPc;
                            s.funcWaitTicks = 1;
                            return;
                        } else {
                            s.loopStack.remove(s.loopStack.size() - 1);
                            s.funcPc++;
                        }
                    } else {
                        s.funcPc++;
                    }
                }
                default -> {
                    executeSingleAction(bot, s, step);
                    s.funcPc++;
                }
            }
        }

        if (s.funcPc >= steps.size()) {
            s.runningFuncName = null;
            s.loopStack.clear();
        }
    }

    private static void executeSingleAction(ServerPlayerEntity bot, PvPState s, FunctionManager.FuncStep step) {
        switch (step.type) {
            case "WIND_CHARGE" -> startWindCharge(bot);
            case "MACE_ATTACK" -> startMaceAttack(bot);
            case "CRIT" -> startCrit(bot);
            case "BREACH_SWAP" -> startBreachSwap(bot);
            case "LUNGE_SWAP" -> startLungeSwap(bot);
            case "CART" -> startCart(bot);
            case "COBWEB" -> startCobweb(bot);
            case "PEARL_BACK" -> startPearlBack(bot);
            case "HEAL" -> startHeal(bot, step.arg);
            case "SHIELD" -> { if (step.ticks > 0) holdShield(bot, step.ticks); else releaseShield(bot); }
            case "AUTO_AXE" -> s.autoAxe = "ON".equalsIgnoreCase(step.arg);
            case "WTAP" -> s.wTap = "ON".equalsIgnoreCase(step.arg);
            case "STRAFE" -> s.strafe = "ON".equalsIgnoreCase(step.arg);
            case "ATTACK" -> {
                Entity t = findNearestTarget(bot, 4.2);
                if (t != null) bot.attack(t);
                bot.swingHand(Hand.MAIN_HAND, true);
            }
            case "USE" -> {
                if (bot.getEntityWorld() instanceof ServerWorld sw) {
                    bot.interactionManager.interactItem(bot, sw, bot.getMainHandStack(), Hand.MAIN_HAND);
                }
            }
            case "JUMP" -> { if (bot.isOnGround()) bot.jump(); }
            case "SNEAK" -> {
                if (step.ticks > 0) s.sneakTicks = step.ticks;
                else bot.setSneaking(false);
            }
            case "SWAP_OFFHAND" -> {
                ItemStack main = bot.getMainHandStack();
                ItemStack off = bot.getOffHandStack();
                bot.setStackInHand(Hand.MAIN_HAND, off);
                bot.setStackInHand(Hand.OFF_HAND, main);
            }
            case "SLOT" -> {
                int sl = (int) parseDouble(step.arg, 1) - 1;
                if (sl >= 0 && sl < 9) bot.getInventory().setSelectedSlot(sl);
            }
            case "MOVE" -> {
                s.activeMoveDir = step.arg;
                s.activeMoveTicks = Math.max(1, step.ticks);
            }
            case "LOOK" -> {
                applyLookDirection(bot, step.arg);
                if (step.ticks > 0) {
                    s.activeLookDir = step.arg;
                    s.activeLookTicks = step.ticks;
                }
            }
            case "LOOK_PITCH" -> bot.setPitch((float) parseDouble(step.arg, 0));
            case "AIMLOCK" -> {
                if ("OFF".equalsIgnoreCase(step.arg)) {
                    if (step.ticks > 0) s.aimPauseTicks = step.ticks;
                    else s.aimTargetUuid = null;
                } else {
                    Entity t = findNearestTarget(bot, 32.0);
                    if (t != null) s.aimTargetUuid = t.getUuid();
                    s.aimPauseTicks = 0;
                }
            }
            case "AVOID" -> {
                s.avoidBlockId = step.arg.toLowerCase();
                s.avoidTicks = Math.max(1, step.ticks);
            }
        }
    }

    private static void applyLookDirection(ServerPlayerEntity bot, String dir) {
        switch (dir.toUpperCase()) {
            case "NORTH" -> bot.setYaw(180f);
            case "SOUTH" -> bot.setYaw(0f);
            case "WEST" -> bot.setYaw(90f);
            case "EAST" -> bot.setYaw(-90f);
            case "AWAY" -> bot.setYaw(MathHelper.wrapDegrees(bot.getYaw() + 180f));
            case "TARGET" -> {
                Entity t = findNearestTarget(bot, 32.0);
                if (t != null) lookAtBoxSmooth(bot, t.getBoundingBox(), 1.0f);
            }
        }
    }

    private static boolean checkCondition(ServerPlayerEntity bot, String cond) {
        if (cond == null) return false;
        if (cond.startsWith("DIST<")) {
            double d = parseDouble(cond.substring(5), 4.0);
            return findNearestTarget(bot, d) != null;
        }
        if (cond.startsWith("HP<")) {
            double hp = parseDouble(cond.substring(3), 10.0);
            return bot.getHealth() < hp;
        }
        if ("ON_GROUND".equals(cond)) return bot.isOnGround();
        if ("MACE_READY".equals(cond)) return predictMaceHit(bot) > 0;
        if ("TARGET_BLOCKING".equals(cond)) {
            Entity t = findNearestTarget(bot, 4.5);
            return t instanceof LivingEntity le && le.isBlocking();
        }
        return false;
    }

    private static int findMatchingEnd(List<FunctionManager.FuncStep> steps, int openIdx) {
        int depth = 0;
        for (int i = openIdx; i < steps.size(); i++) {
            String t = steps.get(i).type;
            if (t.equals("REPEAT") || t.equals("REPEAT_FOREVER") || t.equals("REPEAT_UNTIL") || t.equals("WHILE") || t.equals("IF_DIST") || t.equals("IF_VAR")) depth++;
            else if (t.equals("END_BLOCK")) {
                depth--;
                if (depth <= 0) return i;
            }
        }
        return steps.size() - 1;
    }

    private static double parseDouble(String s, double def) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return def; }
    }

    private static int findPotionSlot(ServerPlayerEntity bot, String type) {
        boolean wantSplash = type.startsWith("splash");
        boolean wantStrong = type.endsWith("2");
        PlayerInventory inv = bot.getInventory();
        for (int i = 0; i < 9; i++) {
            ItemStack st = inv.getStack(i);
            boolean isRightItem = wantSplash ? st.isOf(Items.SPLASH_POTION) : st.isOf(Items.POTION);
            if (!isRightItem) continue;
            String comp = st.getComponents().toString();
            if (wantStrong && comp.contains("strong_healing")) return i;
            if (!wantStrong && comp.contains("healing") && !comp.contains("strong_healing")) return i;
        }
        return -1;
    }

    private static int findItem(ServerPlayerEntity bot, Item item) {
        PlayerInventory inv = bot.getInventory();
        for (int i = 0; i < 9; i++) {
            if (inv.getStack(i).isOf(item)) return i;
        }
        return -1;
    }

    private static int findAxe(ServerPlayerEntity bot) {
        PlayerInventory inv = bot.getInventory();
        for (int i = 0; i < 9; i++) {
            String id = Registries.ITEM.getId(inv.getStack(i).getItem()).getPath();
            if (id.endsWith("_axe")) return i;
        }
        return -1;
    }

    private static int findSpear(ServerPlayerEntity bot) {
        PlayerInventory inv = bot.getInventory();
        for (int i = 0; i < 9; i++) {
            String id = Registries.ITEM.getId(inv.getStack(i).getItem()).getPath();
            if (id.endsWith("_spear")) return i;
        }
        return -1;
    }

    private static int findRail(ServerPlayerEntity bot) {
        int r = findItem(bot, Items.RAIL);
        if (r != -1) return r;
        r = findItem(bot, Items.POWERED_RAIL);
        if (r != -1) return r;
        return findItem(bot, Items.ACTIVATOR_RAIL);
    }

    private static Entity findNearestTarget(ServerPlayerEntity bot, double range) {
        Box box = bot.getBoundingBox().expand(range);
        Entity best = null;
        double bestDist = range * range;
        for (Entity e : bot.getEntityWorld().getOtherEntities(bot, box, ent -> ent instanceof ServerPlayerEntity && ent.isAlive() && !ent.isSpectator())) {
            double d = bot.squaredDistanceTo(e);
            if (d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        return best;
    }

    private static void lookAtBoxSmooth(ServerPlayerEntity bot, Box box, float smooth) {
        Vec3d eyes = bot.getEyePos();
        double cx = Math.max(box.minX, Math.min(eyes.x, box.maxX));
        double cy = Math.max(box.minY, Math.min(eyes.y, box.maxY));
        double cz = Math.max(box.minZ, Math.min(eyes.z, box.maxZ));
        double dx = cx - eyes.x;
        double dy = cy - eyes.y;
        double dz = cz - eyes.z;
        double h = Math.sqrt(dx * dx + dz * dz);
        float targetYaw = (float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0f;
        float targetPitch = (float) -(Math.atan2(dy, h) * 180.0 / Math.PI);
        float yawDiff = MathHelper.wrapDegrees(targetYaw - bot.getYaw());
        float pitchDiff = targetPitch - bot.getPitch();
        bot.setYaw(bot.getYaw() + yawDiff * smooth);
        bot.setPitch(bot.getPitch() + pitchDiff * smooth);
    }

    private static void lookAtVec(ServerPlayerEntity bot, Vec3d target) {
        Vec3d eyes = bot.getEyePos();
        double dx = target.x - eyes.x;
        double dy = target.y - eyes.y;
        double dz = target.z - eyes.z;
        double h = Math.sqrt(dx * dx + dz * dz);
        bot.setYaw((float) (Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0f);
        bot.setPitch((float) -(Math.atan2(dy, h) * 180.0 / Math.PI));
    }
}
