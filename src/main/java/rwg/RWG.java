package rwg;

import java.lang.reflect.Field;

import net.minecraft.command.ICommandManager;
import net.minecraft.command.ServerCommandManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.marrybye.rwg.CommonProxy;
import com.marrybye.rwg.compat.AquaCompat;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.Mod.EventHandler;
import cpw.mods.fml.common.Mod.Instance;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.event.FMLServerStoppingEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import rwg.biomes.base.BaseBiomes;
import rwg.commands.RwgBiomeListsCommand;
import rwg.commands.RwgBugInfoCommand;
import rwg.commands.RwgEffectivenessCommand;
import rwg.commands.RwgNoiseCommand;
import rwg.commands.RwgPreviewCommand;
import rwg.config.ConfigRWG;
import rwg.data.VillageMaterials;
import rwg.support.Support;
import rwg.world.RwgWorldSavedData;
import rwg.world.WorldTypeRealistic;

@Mod(
    modid = RWG.MODID,
    name = RWG.NAME,
    version = com.marrybye.rwg.Tags.VERSION,
    acceptableRemoteVersions = "*",
    guiFactory = "com.marrybye.rwg.client.RwgConfigScreenFactory",
    dependencies = "required-after:gtnhlib@[0.12.17,);required-after:unimixins;required-after:hodgepodge@[2.8.23,);"
        + "after:angelica;required-after:lwjgl3ify@[3.1.1,);required-after:configui;"
        + "after:neorism;after:aquaacrobatics;after:snowfall;after:immersivecavegen")
public class RWG {

    public static final String MODID = "rwg";
    public static final String NAME = "Realistic World Gen";
    public static final Logger LOG = LogManager.getLogger(MODID);

    @Instance(RWG.MODID)
    public static RWG instance;

    @SidedProxy(clientSide = "com.marrybye.rwg.ClientProxy", serverSide = "com.marrybye.rwg.CommonProxy")
    public static CommonProxy proxy;

    /** World type name stays RWG so existing worlds keep loading after the fork. */
    public static final WorldTypeRealistic worldtype = (new WorldTypeRealistic("RWG"));

    @EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        instance = this;
        proxy.preInit(event);

        ConfigRWG.init(event);
        // BaseBiomes must run before AquaCompat.init(): RealisticBiomeBase's static ocean biomes read RWGBiomes
        // base fields when the class initializes, and AquaCompat creates RealisticBiomeOcean wrappers.
        BaseBiomes.load();
        AquaCompat.init();
        BaseBiomes.syncAquaOceanBiomes();
        hideVanillaWorldTypes();
        com.marrybye.rwg.metrics.MetricsRegistry.init();

        MinecraftForge.TERRAIN_GEN_BUS.register(new VillageMaterials());
        MinecraftForge.EVENT_BUS.register(this);
    }

    /** Hides vanilla world types from the world creation screen while keeping them registered for existing saves. */
    private static void hideVanillaWorldTypes() {
        Field canBeCreated = null;
        for (String name : new String[] { "field_77140_h", "canBeCreated" }) {
            try {
                canBeCreated = WorldType.class.getDeclaredField(name);
                canBeCreated.setAccessible(true);
                break;
            } catch (NoSuchFieldException ignored) {}
        }
        if (canBeCreated == null) return;
        for (WorldType wt : WorldType.worldTypes) {
            if (wt != null && wt != worldtype) {
                try {
                    canBeCreated.setBoolean(wt, false);
                } catch (Throwable ignored) {}
            }
        }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (event.world != null && event.world.provider.dimensionId == 0) {
            if (!event.world.isRemote) {
                RwgWorldSavedData.clearInstance();
                com.marrybye.rwg.metrics.MetricsRegistry.stopSession();
            } else {
                proxy.clearPreviewCache();
            }
        }
    }

    @EventHandler
    public void serverStopping(FMLServerStoppingEvent event) {
        com.marrybye.rwg.metrics.MetricsRegistry.stopSession();
    }

    @EventHandler
    public void Init(FMLInitializationEvent event) {
        proxy.init(event);
    }

    @EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        Support.init();
    }

    @EventHandler
    public void serverStart(FMLServerStartingEvent event) {
        MinecraftServer server = event.getServer();
        ICommandManager command = server.getCommandManager();
        ServerCommandManager manager = (ServerCommandManager) command;

        manager.registerCommand(new RwgNoiseCommand());
        manager.registerCommand(new RwgBugInfoCommand());
        manager.registerCommand(new RwgBiomeListsCommand());
        manager.registerCommand(new RwgPreviewCommand());
        manager.registerCommand(new RwgEffectivenessCommand());
    }
}
