package com.zacmods.echo.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.component.ResolvableProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Mannequin keeps its setters private (they are only meant for NBT loading),
 * so we reach them through invokers.
 */
@Mixin(Mannequin.class)
public interface MannequinAccessor {
    @Invoker("setProfile")
    void echo$setProfile(ResolvableProfile profile);

    @Invoker("setImmovable")
    void echo$setImmovable(boolean immovable);

    @Invoker("setDescription")
    void echo$setDescription(Component description);

    @Invoker("setHideDescription")
    void echo$setHideDescription(boolean hide);
}
