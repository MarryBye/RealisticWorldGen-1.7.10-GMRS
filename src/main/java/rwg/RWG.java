package rwg;

import net.minecraft.command.ICommandManager;
import net.minecraft.command.ServerCommandManager;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.MinecraftForge;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.marrybye.rwg.CommonProxy;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.Mod.EventHandler;
import cpw.mods.fml.common.Mod.Instance;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import rwg.biomes.base.BaseBiomes;
import rwg.commands.RwgBiomeListsCommand;
import rwg.commands.RwgBugInfoCommand;
import rwg.commands.RwgNoiseCommand;
import rwg.config.ConfigRWG;
import rwg.data.VillageMaterials;
import rwg.handlers.LoginHandler;
import rwg.support.Support;
import rwg.world.WorldTypeRealistic;

@Mod(
    modid = RWG.MODID,
    name = RWG.NAME,
    version = com.marrybye.rwg.Tags.VERSION,
    acceptableRemoteVersions = "*",
    guiFactory = "com.marrybye.rwg.client.RwgConfigScreenFactory",
    dependencies = "required-after:gtnhlib@[0.12.17,);required-after:unimixins;required-after:hodgepodge@[2.8.23,);"
        + "required-after:angelica@[2.2.52,);required-after:lwjgl3ify@[3.1.1,);required-after:configui;"
        + "after:neorism;before:aquaacrobatics;after:snowfall")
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
        BaseBiomes.load();

        MinecraftForge.TERRAIN_GEN_BUS.register(new VillageMaterials());

        FMLCommonHandler.instance()
            .bus()
            .register(new LoginHandler());
        // MinecraftForge.TERRAIN_GEN_BUS.register(new TreeReplacement());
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
    }
}
