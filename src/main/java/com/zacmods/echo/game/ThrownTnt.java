package com.zacmods.echo.game;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.phys.Vec3;

/** TNT thrown like a grenade by a live player or a ghost. Explosions never break blocks in Echo. */
public final class ThrownTnt {
    private static final int FUSE_TICKS = 40;
    private static final double SPEED = 0.9;

    private ThrownTnt() {
    }

    public static void throwFrom(ServerLevel level, LivingEntity thrower) {
        Vec3 look = thrower.getLookAngle();
        PrimedTnt tnt = new PrimedTnt(level, thrower.getX(), thrower.getEyeY() - 0.3, thrower.getZ(), thrower);
        tnt.setFuse(FUSE_TICKS);
        tnt.setDeltaMovement(look.x * SPEED, look.y * SPEED + 0.15, look.z * SPEED);
        level.addFreshEntity(tnt);
        level.playSound(null, thrower.getX(), thrower.getY(), thrower.getZ(), SoundEvents.TNT_PRIMED, SoundSource.PLAYERS, 1.0F, 1.0F);
    }
}
