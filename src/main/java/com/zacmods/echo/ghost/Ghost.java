package com.zacmods.echo.ghost;

import com.zacmods.echo.game.Side;
import com.zacmods.echo.game.SwordTier;
import com.zacmods.echo.game.Openables;
import com.zacmods.echo.game.PickupType;
import com.zacmods.echo.game.Pickups;
import com.zacmods.echo.game.ThrownTnt;
import com.zacmods.echo.game.TeamArmor;
import com.zacmods.echo.game.TeamColor;
import com.zacmods.echo.mixin.MannequinAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.SwingAnimation;
import org.jetbrains.annotations.Nullable;

/**
 * One replaying copy of a player from an earlier round: a vanilla mannequin
 * moved through the recorded frames.
 */
public final class Ghost {
    /** Ticks for an iron sword to recharge fully (attack speed 1.6). */
    private static final float SWORD_RECHARGE_TICKS = 12.5F;

    private final RoundRecording recording;
    /** The side's color for this match, used for the nametag and armor. */
    private final TeamColor color;
    private @Nullable Mannequin entity;
    private boolean dead;
    private boolean finished;
    private int lastSwingTick = -100;
    private Frame.HeldItem shownItem = null;
    private float lastHealth = -1.0F;
    /** What this ghost has picked up this round; it only throws or fires what it actually has. */
    private int tnt;
    private int spectralArrows;
    private int harmingArrows;

    public Ghost(RoundRecording recording, TeamColor color) {
        this.recording = recording;
        this.color = color;
    }

    public Side side() {
        return this.recording.side();
    }

    public SwordTier sword() {
        return this.recording.sword();
    }

    public int round() {
        return this.recording.round();
    }

    public @Nullable Mannequin entity() {
        return this.entity;
    }

    /** True while the ghost is in the world and still replaying. */
    public boolean isActive() {
        return this.entity != null && !this.dead && !this.finished && !this.entity.isRemoved();
    }

    /** Collects a pickup this ghost walked over. Echo shards only count for live players. */
    public void collect(PickupType type) {
        switch (type) {
            case TNT -> this.tnt++;
            case SPECTRAL_ARROWS -> this.spectralArrows += Pickups.SPECTRAL_ARROW_COUNT;
            case HARMING_ARROWS -> this.harmingArrows += Pickups.HARMING_ARROW_COUNT;
            case HEALTH -> {
                if (this.entity != null) {
                    this.entity.heal(Pickups.HEAL);
                }
            }
            case ECHO_SHARD -> {
            }
        }
    }

    public void spawn(ServerLevel level, float baseHealth) {
        float health = baseHealth + Pickups.SHARD_GHOST_BONUS * this.recording.shards();
        Mannequin mannequin = new Mannequin(EntityTypes.MANNEQUIN, level);
        var maxHealth = mannequin.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            maxHealth.setBaseValue(health);
        }
        mannequin.setHealth(health);
        MannequinAccessor accessor = (MannequinAccessor) mannequin;
        accessor.echo$setProfile(ResolvableProfile.createResolved(this.recording.profile()));
        accessor.echo$setImmovable(true);
        accessor.echo$setDescription(Component.literal("Round " + this.recording.round()));
        accessor.echo$setHideDescription(true);

        mannequin.setCustomName(this.nameTag(-1.0F));
        mannequin.setCustomNameVisible(true);
        mannequin.setNoGravity(true);
        mannequin.setSilent(true);

        TeamArmor.equip(mannequin, this.color, stack -> stack);

        this.entity = mannequin;
        this.applyFrame(this.recording.frames().getFirst());
        level.addFreshEntity(mannequin);
        this.lastHealth = mannequin.getHealth();

        level.sendParticles(ParticleTypes.REVERSE_PORTAL, mannequin.getX(), mannequin.getY() + 1.0, mannequin.getZ(), 24, 0.3, 0.6, 0.3, 0.05);
    }

    /** "Steve · R2" in the side's color, plus remaining health once the ghost has been hit. */
    private Component nameTag(float health) {
        MutableComponent name = Component.literal(this.recording.playerName() + " · R" + this.recording.round())
                .withStyle(this.color.chatColor());
        if (this.recording.shards() > 0) {
            // One star per echo shard this ghost's round collected
            name.append(Component.literal(" " + "✦".repeat(this.recording.shards())).withStyle(ChatFormatting.AQUA));
        }
        if (health >= 0.0F) {
            name.append(Component.literal("  ❤ " + (int) Math.ceil(health)).withStyle(ChatFormatting.RED));
        }
        return name;
    }

    /** Plays hit feedback when the ghost lost health since the last tick (ghosts are silent, so vanilla plays none). */
    private void checkHit() {
        Mannequin e = this.entity;
        float health = e.getHealth();
        if (this.lastHealth >= 0.0F && health < this.lastHealth && health > 0.0F && e.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, e.getX(), e.getY() + 1.2, e.getZ(), 6, 0.25, 0.4, 0.25, 0.1);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, e.getX(), e.getY() + 1.0, e.getZ(), 4, 0.2, 0.5, 0.2, 0.01);
            level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.VEX_HURT, SoundSource.PLAYERS, 1.0F, 0.8F);
            e.setCustomName(this.nameTag(health));
        }
        this.lastHealth = health;
    }

    /** Replays tick {@code t} of the recording. */
    public void tick(int t, GhostCombat combat) {
        if (!this.isActive()) {
            return;
        }
        if (t >= this.recording.length()) {
            this.fadeOut();
            return;
        }

        this.checkHit();
        this.applyFrame(this.recording.frames().get(t));

        for (GhostEvent event : this.recording.eventsAt(t)) {
            switch (event) {
                case GhostEvent.Swing swing -> {
                    float strength = Math.clamp((t - this.lastSwingTick + 0.5F) / SWORD_RECHARGE_TICKS, 0.0F, 1.0F);
                    this.lastSwingTick = t;
                    this.entity.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
                    combat.melee(this, strength);
                }
                case GhostEvent.ArrowShot shot -> {
                    ArrowKind kind = switch (shot.kind()) {
                        case SPECTRAL -> this.spectralArrows-- > 0 ? ArrowKind.SPECTRAL : ArrowKind.NORMAL;
                        case HARMING -> this.harmingArrows-- > 0 ? ArrowKind.HARMING : ArrowKind.NORMAL;
                        case NORMAL -> ArrowKind.NORMAL;
                    };
                    this.spectralArrows = Math.max(0, this.spectralArrows);
                    this.harmingArrows = Math.max(0, this.harmingArrows);
                    combat.shoot(this, shot.power(), kind);
                }
                case GhostEvent.TntThrow toss -> {
                    if (this.tnt > 0 && this.entity.level() instanceof ServerLevel level) {
                        this.tnt--;
                        ThrownTnt.throwFrom(level, this.entity);
                    }
                }
                case GhostEvent.Openable use -> {
                    if (this.entity.level() instanceof ServerLevel level) {
                        Openables.set(level, use.pos(), use.open());
                    }
                }
            }
        }
    }

    private void applyFrame(Frame frame) {
        Mannequin e = this.entity;
        if (e == null) {
            return;
        }
        e.setPos(frame.x(), frame.y(), frame.z());
        e.setYRot(frame.yaw());
        e.setXRot(frame.pitch());
        e.setYHeadRot(frame.headYaw());
        e.setYBodyRot(frame.bodyYaw());
        e.setPose(frame.sneaking() ? Pose.CROUCHING : Pose.STANDING);

        if (frame.held() != this.shownItem) {
            this.shownItem = frame.held();
            ItemStack stack = switch (frame.held()) {
                case SWORD -> new ItemStack(this.recording.sword().item());
                case BOW -> new ItemStack(Items.BOW);
                case NONE -> ItemStack.EMPTY;
            };
            e.setItemSlot(EquipmentSlot.MAINHAND, stack);
        }
    }

    /** Called when the ghost's health runs out this round. */
    public void kill() {
        if (this.entity == null || this.dead) {
            return;
        }
        this.dead = true;
        if (this.entity.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.SOUL, this.entity.getX(), this.entity.getY() + 1.0, this.entity.getZ(), 16, 0.3, 0.6, 0.3, 0.02);
            level.playSound(null, this.entity.getX(), this.entity.getY(), this.entity.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        this.entity.discard();
    }

    /** Called when the recording runs out. */
    private void fadeOut() {
        this.finished = true;
        if (this.entity == null) {
            return;
        }
        if (this.entity.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.POOF, this.entity.getX(), this.entity.getY() + 1.0, this.entity.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
        }
        this.entity.discard();
    }

    /** Removes the entity without effects (round over or game closing). */
    public void remove() {
        if (this.entity != null && !this.entity.isRemoved()) {
            this.entity.discard();
        }
        this.finished = true;
    }
}
