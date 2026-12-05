package com.carpetrepvp;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PvPController {
    private static final Map<UUID, PvPState> STATES = new ConcurrentHashMap<>();

    public static PvPState getState(ServerPlayerEntity bot) {
        return STATES.computeIfAbsent(bot.getUuid(), k -> new PvPState());
    }

    public static void startCrit(ServerPlayerEntity bot) {
        PvPState s = getState(bot);
        if (bot.isOnGround()) {
            bot.jump();
            s.critStage = 1;
        }
    }

    public static void startMaceAttack(ServerPlayerEntity bot) {
        PvPState s = getState(bot);
        int maceSlot = findItem(bot, Items.MACE);
        if (maceSlot != -1) bot.getInventory().setSelectedSlot(maceSlot);
        if (bot.isOnGround()) {
            int wcSlot = findItem(bot, Items.WIND_CHARGE);
            if (wcSlot != -1) {
                startWindCharge(bot);
            } else {
                bot.addVelocity(0, 0.85, 0);
            }
        }
        s.maceStage = 1;
    }

    public static void startBreachSwap(ServerPlayerEntity bot) {
        PvPState s = getState(bot);
        PlayerInventory inv = bot.getInventory();
        int maceSlot = findItem(bot, Items.MACE);
        if (maceSlot != -1) {
            s.savedSlot = inv.getSelectedSlot();
            inv.setSelectedSlot(maceSlot);
            s.breachStage = 1;
        }
    }

    public static void startLungeSwap(ServerPlayerEntity bot) {
        PvPState s = getState(bot);
        PlayerInventory inv = bot.getInventory();
        int spearSlot = findSpear(bot);
        if (spearSlot != -1) {
            s.savedSlot = inv.getSelectedSlot();
            inv.setSelectedSlot(spearSlot);
            s.lungeStage = 1;
        }
    }

    public static void startWindCharge(ServerPlayerEntity bot) {
        PvPState s = getState(bot);
        int wcSlot = findItem(bot, Items.WIND_CHARGE);
        if (wcSlot == -1) return;
        s.savedYaw = bot.getYaw();
        s.savedPitch = bot.getPitch();
        bot.getInventory().setSelectedSlot(wcSlot);
        bot.setPitch(90.0f);
        s.windStage = 1;
    }

    public static void startCart(ServerPlayerEntity bot) {
        getState(bot).cartStage = 1;
    }

    public static void holdShield(ServerPlayerEntity bot, int ticks) {
        PvPState s = getState(bot);
        s.shieldTicks = ticks;
        if (bot.getOffHandStack().isOf(Items.SHIELD)) {
            bot.setCurrentHand(Hand.OFF_HAND);
        } else if (bot.getMainHandStack().isOf(Items.SHIELD)) {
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

        if (s.aimTargetUuid != null) {
            Entity target = sw.getEntity(s.aimTargetUuid);
            if (target != null && target.isAlive()) {
                lookAtBox(bot, target.getBoundingBox());
            }
        }

        if (s.shieldTicks > 0) {
            s.shieldTicks--;
            if (!bot.isUsingItem() && bot.getOffHandStack().isOf(Items.SHIELD)) {
                bot.setCurrentHand(Hand.OFF_HAND);
            }
            if (s.shieldTicks == 0) releaseShield(bot);
        }

        // Breach Swap (тик 1: удар булавой, тик 2: возврат оружия)
        if (s.breachStage == 1) {
            Entity target = findNearestTarget(bot, 4.2);
            if (target != null) {
                bot.attack(target);
                bot.swingHand(Hand.MAIN_HAND, true);
            }
            s.breachStage = 2;
        } else if (s.breachStage == 2) {
            bot.getInventory().setSelectedSlot(s.savedSlot);
            s.breachStage = 0;
        }

        // Lunge Swap (тик 1: выпад копьём, тик 2: возврат оружия)
        if (s.lungeStage == 1) {
            Entity target = findNearestTarget(bot, 4.8);
            if (target != null) {
                bot.attack(target);
            }
            bot.swingHand(Hand.MAIN_HAND, true);
            s.lungeStage = 2;
        } else if (s.lungeStage == 2) {
            bot.getInventory().setSelectedSlot(s.savedSlot);
            s.lungeStage = 0;
        }

        if (s.windStage == 1) {
            bot.interactionManager.interactItem(bot, sw, bot.getMainHandStack(), Hand.MAIN_HAND);
            s.windStage = 2;
        } else if (s.windStage == 2) {
            bot.setYaw(s.savedYaw);
            bot.setPitch(s.savedPitch);
            int sword = findItem(bot, Items.NETHERITE_SWORD);
            if (sword != -1 && s.maceStage == 0) bot.getInventory().setSelectedSlot(sword);
            s.windStage = 0;
        }

        if (s.critStage == 1) {
            if (!bot.isOnGround() && bot.getVelocity().y < -0.05 && bot.fallDistance > 0.08f) {
                Entity target = findNearestTarget(bot, 3.6);
                if (target != null) {
                    boolean wasSprinting = bot.isSprinting();
                    bot.setSprinting(false);
                    bot.attack(target);
                    bot.swingHand(Hand.MAIN_HAND, true);
                    bot.setSprinting(wasSprinting);
                }
                s.critStage = 0;
            } else if (bot.isOnGround() && bot.getVelocity().y <= 0) {
                s.critStage = 0;
            }
        }

        if (s.maceStage == 1) {
            if (!bot.isOnGround() && bot.getVelocity().y < -0.1 && bot.fallDistance > 1.6f) {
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
                s.cartStage = 0;
            }
        }
    }

    private static int findItem(ServerPlayerEntity bot, Item item) {
        PlayerInventory inv = bot.getInventory();
        for (int i = 0; i < 9; i++) {
            if (inv.getStack(i).isOf(item)) return i;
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

    private static void lookAtBox(ServerPlayerEntity bot, Box box) {
        Vec3d eyes = bot.getEyePos();
        double cx = Math.max(box.minX, Math.min(eyes.x, box.maxX));
        double cy = Math.max(box.minY, Math.min(eyes.y, box.maxY));
        double cz = Math.max(box.minZ, Math.min(eyes.z, box.maxZ));
        lookAtVec(bot, new Vec3d(cx, cy, cz));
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
