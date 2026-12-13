package com.marrybye.rwg.network;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.WorldServer;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import rwg.config.ConfigRWG;

/** Client-to-server packet requesting teleportation to a selected coordinate from {@code /rwg_preview}. */
public class PacketPreviewTeleport implements IMessage {

    public int targetX;
    public int targetZ;

    public PacketPreviewTeleport() {}

    public PacketPreviewTeleport(int targetX, int targetZ) {
        this.targetX = targetX;
        this.targetZ = targetZ;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.targetX = buf.readInt();
        this.targetZ = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(this.targetX);
        buf.writeInt(this.targetZ);
    }

    public static class Handler implements IMessageHandler<PacketPreviewTeleport, IMessage> {

        @Override
        public IMessage onMessage(PacketPreviewTeleport message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            if (player == null || player.worldObj == null || player.dimension != 0) {
                return null;
            }
            if (!player.capabilities.isCreativeMode && !player.canCommandSenderUseCommand(2, "tp")) {
                player.addChatMessage(new ChatComponentTranslation("rwg.preview.tp.denied"));
                return null;
            }

            int x = Math.max(-29000000, Math.min(29000000, message.targetX));
            int z = Math.max(-29000000, Math.min(29000000, message.targetZ));
            WorldServer world = player.getServerForPlayer();
            // Ensure target chunk is loaded so we compute a safe landing elevation above water or terrain.
            world.getChunkFromBlockCoords(x, z);
            int topY = world.getTopSolidOrLiquidBlock(x, z);
            int safeY = Math.max(ConfigRWG.seaLevel + 2, Math.min(250, topY + 2));

            player.fallDistance = 0.0F;
            player.setPositionAndUpdate(x + 0.5D, safeY, z + 0.5D);
            player.addChatMessage(new ChatComponentTranslation("rwg.preview.tp.done", x, safeY, z));
            return null;
        }
    }
}
