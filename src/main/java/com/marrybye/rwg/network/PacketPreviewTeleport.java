package com.marrybye.rwg.network;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.WorldServer;

import com.marrybye.rwg.server.ServerTasks;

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
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            if (player == null) {
                return null;
            }
            final int x = clamp(message.targetX);
            final int z = clamp(message.targetZ);
            // Netty thread: world access, chunk loading and entity movement have to happen on the server thread,
            // otherwise the player's chunk map is updated from two threads and the client never receives terrain.
            ServerTasks.schedule(new Runnable() {

                @Override
                public void run() {
                    teleport(player, x, z);
                }
            });
            return null;
        }

        private static int clamp(int value) {
            return Math.max(-29000000, Math.min(29000000, value));
        }

        private static void teleport(EntityPlayerMP player, int x, int z) {
            if (player.playerNetServerHandler == null || player.worldObj == null || player.dimension != 0) {
                return;
            }
            if (!player.capabilities.isCreativeMode && !player.canCommandSenderUseCommand(2, "tp")) {
                player.addChatMessage(new ChatComponentTranslation("rwg.preview.tp.denied"));
                return;
            }

            WorldServer world = player.getServerForPlayer();
            // Bypass Hodgepodge's ChunkGenScheduler guard while pre-loading the 3x3 landing area so the landing chunk
            // is genuinely loaded and populated instead of returning defaultEmptyChunk (topY == 0 -> buried at Y=65).
            int cx = x >> 4;
            int cz = z >> 4;
            boolean previousFinding = world.findingSpawnPoint;
            world.findingSpawnPoint = true;
            int topY;
            try {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        world.theChunkProviderServer.loadChunk(cx + dx, cz + dz);
                    }
                }
                topY = world.getTopSolidOrLiquidBlock(x, z);
            } finally {
                world.findingSpawnPoint = previousFinding;
            }
            int safeY = Math.max(ConfigRWG.seaLevel + 2, Math.min(250, topY + 2));

            player.mountEntity(null);
            player.fallDistance = 0.0F;
            player.setPositionAndUpdate(x + 0.5D, safeY, z + 0.5D);
            world.getPlayerManager()
                .updatePlayerPertinentChunks(player);
            player.addChatMessage(new ChatComponentTranslation("rwg.preview.tp.done", x, safeY, z));
        }
    }
}
