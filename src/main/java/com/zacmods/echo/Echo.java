package com.zacmods.echo;

import com.zacmods.echo.block.EchoBlocks;
import com.zacmods.echo.game.EchoConfig;
import com.zacmods.echo.game.EchoWaiting;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import xyz.nucleoid.plasmid.api.game.GameType;
import xyz.nucleoid.plasmid.api.game.GameTypes;

public final class Echo implements ModInitializer {
    public static final String ID = "echo";
    public static final Logger LOGGER = LogManager.getLogger(ID);

    public static final GameType<EchoConfig> TYPE = GameTypes.register(
            id("echo"),
            EchoConfig.CODEC,
            EchoWaiting::open
    );

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    @Override
    public void onInitialize() {
        EchoBlocks.register();
        LOGGER.info("Echo loaded");
    }
}
