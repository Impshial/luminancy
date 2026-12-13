package dev.luminancy;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(Luminancy.MOD_ID)
public final class Luminancy {
    public static final String MOD_ID = "luminancy";

    public Luminancy(FMLJavaModLoadingContext context) {
        var info = context.getContainer().getModInfo();
        LogUtils.getLogger().info("Loaded {} ({}) {}", info.getDisplayName(), info.getModId(), info.getVersion());
    }
}
