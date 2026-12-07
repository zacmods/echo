package com.zacmods.echo.game;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public enum Side {
    A("Blue", ChatFormatting.BLUE),
    B("Red", ChatFormatting.RED);

    private final String displayName;
    private final ChatFormatting color;

    Side(String displayName, ChatFormatting color) {
        this.displayName = displayName;
        this.color = color;
    }

    public Side other() {
        return this == A ? B : A;
    }

    public ChatFormatting color() {
        return this.color;
    }

    public MutableComponent label() {
        return Component.literal(this.displayName).withStyle(this.color);
    }
}
