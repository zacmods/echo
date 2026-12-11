package com.zacmods.echo.ghost;

import com.zacmods.echo.game.Side;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Turns a ghost's recorded swings and shots into real attacks.
 */
public final class GhostCombat {
    private static final double REACH = 3.0;

    /** Tells which side an entity (live player or ghost) is on, or null for neither. */
    public interface Sides {
        @Nullable Side sideOf(Entity entity);
    }

    private final ServerLevel level;
    private final Sides sides;

    public GhostCombat(ServerLevel level, Sides sides) {
        this.level = level;
        this.sides = sides;
    }

    /** Ray from the ghost's eyes along its look; the first enemy hit takes sword damage. */
    public void melee(Ghost ghost, float strength) {
        Mannequin attacker = ghost.entity();
        if (attacker == null) {
            return;
        }

        Vec3 eye = attacker.getEyePosition();
        Vec3 look = Vec3.directionFromRotation(attacker.getXRot(), attacker.getYRot());
        Vec3 end = eye.add(look.scale(REACH));

        BlockHitResult wall = this.level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, attacker));
        if (wall.getType() != HitResult.Type.MISS) {
            end = wall.getLocation();
        }

        LivingEntity target = null;
        double best = Double.MAX_VALUE;
        AABB search = new AABB(eye, end).inflate(1.0);
        for (Entity candidate : this.level.getEntities(attacker, search, e -> e instanceof LivingEntity living && living.isAlive() && !e.isSpectator())) {
            Side side = this.sides.sideOf(candidate);
            if (side == null || side == ghost.side()) {
                continue;
            }
            Optional<Vec3> hit = candidate.getBoundingBox().inflate(candidate.getPickRadius()).clip(eye, end);
            if (hit.isPresent()) {
                double distance = eye.distanceToSqr(hit.get());
                if (distance < best) {
                    best = distance;
                    target = (LivingEntity) candidate;
                }
            }
        }

        if (target != null) {
            float damage = ghost.sword().damage() * (0.2F + strength * strength * 0.8F);
            target.hurtServer(this.level, this.level.damageSources().mobAttack(attacker), damage);
        }
    }

    /** Fires a real arrow from the ghost along its current look, at the recorded draw power. */
    public void shoot(Ghost ghost, float power, ArrowKind kind) {
        Mannequin shooter = ghost.entity();
        if (shooter == null || power < 0.1F) {
            return;
        }

        AbstractArrow arrow = switch (kind) {
            case SPECTRAL -> new net.minecraft.world.entity.projectile.arrow.SpectralArrow(this.level, shooter, new ItemStack(Items.SPECTRAL_ARROW), new ItemStack(Items.BOW));
            // The arrow takes its Instant Damage effect from the tipped arrow stack
            case HARMING -> new Arrow(this.level, shooter, com.zacmods.echo.game.PickupType.harmingArrows(1), new ItemStack(Items.BOW));
            case NORMAL -> new Arrow(this.level, shooter, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
        };
        arrow.shootFromRotation(shooter, shooter.getXRot(), shooter.getYRot(), 0.0F, power * 3.0F, 1.0F);
        arrow.setCritArrow(power >= 1.0F);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        this.level.addFreshEntity(arrow);

        float pitch = 1.0F / (this.level.getRandom().nextFloat() * 0.4F + 1.2F) + power * 0.5F;
        this.level.playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1.0F, pitch);
    }
}
