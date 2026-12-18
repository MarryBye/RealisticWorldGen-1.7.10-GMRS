package rwg.commands;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentTranslation;

import com.marrybye.rwg.metrics.MetricsRegistry;
import com.marrybye.rwg.network.PacketOpenEffectiveness;
import com.marrybye.rwg.network.RwgNetwork;

/** Opens the per-dimension performance screen (OP-only, idle until the player presses Start). */
public class RwgEffectivenessCommand extends CommandBase {

    @Override
    public String getCommandName() {
        return "rwg_effectiveness";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/rwg_effectiveness";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (!(sender instanceof EntityPlayerMP)) {
            sender.addChatMessage(new ChatComponentTranslation("rwg.eff.player_only"));
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) sender;
        RwgNetwork.CHANNEL.sendTo(
            new PacketOpenEffectiveness(
                MetricsRegistry.isRecording(),
                MetricsRegistry.currentDurationMs(),
                MetricsRegistry.lastCompletedSnapshot(),
                MetricsRegistry.lastReportPath()),
            player);
    }
}
