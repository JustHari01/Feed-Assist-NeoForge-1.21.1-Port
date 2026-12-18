package dev.hariporter.feedassist;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

@Mod(FeedAssist.ID)
public final class FeedAssist {
    public static final String ID="feedassist", FILE="feed-assist-neoforge.toml";
    public static final int MAX_SECONDARY_ATTEMPTS=64;
    private static final ModConfigSpec.Builder B=new ModConfigSpec.Builder();
    public static final ModConfigSpec.BooleanValue ENABLED=B.comment("Right-click a ready adult normally with valid food to assist nearby eligible animals.").define("enabled",true);
    public static final ModConfigSpec.IntValue RANGE=B.comment("Spherical range from the player in blocks. May include eligible animals beyond a fence/wall; native interaction permission hooks still apply.").defineInRange("radius",10,2,10);
    private static final ModConfigSpec SPEC=B.build();
    public FeedAssist(ModContainer c){c.registerConfig(ModConfig.Type.COMMON,SPEC,FILE);}
    public static boolean enabled(){return !SPEC.isLoaded()||ENABLED.get();}
    public static int radius(){return SPEC.isLoaded()?RANGE.get():10;}
}
