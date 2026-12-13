package rwg.commands;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.common.DimensionManager;

import com.marrybye.rwg.network.PacketOpenPreview;
import com.marrybye.rwg.network.RwgNetwork;

import rwg.world.RwgWorldSavedData;

/** Opens the interactive RWG world preview map in-game, centered on the player, with optional teleportation. */
public class RwgPreviewCommand extends CommandBase {

    @Override
    public String getCommandName() {
        return "rwg_preview";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/rwg_preview";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public boolean canCommandSenderUseCommand(ICommandSender sender) {
        return sender instanceof EntityPlayerMP;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (!(sender instanceof EntityPlayerMP)) {
            sender.addChatMessage(new ChatComponentTranslation("rwg.preview.player_only"));
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) sender;
        World overworld = DimensionManager.getWorld(0);
        if (overworld == null) {
            sender.addChatMessage(new ChatComponentTranslation("rwg.biomelists.no_world"));
            return;
        }
        long seed = overworld.getSeed();
        int px = (int) Math.floor(player.posX);
        int pz = (int) Math.floor(player.posZ);
        boolean legacy = RwgWorldSavedData.getBiomeListVersion(overworld) == RwgWorldSavedData.BIOME_LIST_LEGACY;
        boolean canTeleport = player.dimension == 0
            && (player.capabilities.isCreativeMode || player.canCommandSenderUseCommand(2, "tp"));

        RwgNetwork.CHANNEL.sendTo(new PacketOpenPreview(seed, px, pz, legacy, canTeleport), player);
    }
}
