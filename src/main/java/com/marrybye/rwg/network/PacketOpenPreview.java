package com.marrybye.rwg.network;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import rwg.RWG;

/** Server-to-client packet instructing the client to open the in-game RWG world preview screen. */
public class PacketOpenPreview implements IMessage {

    public long seed;
    public int playerX;
    public int playerZ;
    public boolean legacyBiomeLists;
    public boolean canTeleport;

    public PacketOpenPreview() {}

    public PacketOpenPreview(long seed, int playerX, int playerZ, boolean legacyBiomeLists, boolean canTeleport) {
        this.seed = seed;
        this.playerX = playerX;
        this.playerZ = playerZ;
        this.legacyBiomeLists = legacyBiomeLists;
        this.canTeleport = canTeleport;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.seed = buf.readLong();
        this.playerX = buf.readInt();
        this.playerZ = buf.readInt();
        this.legacyBiomeLists = buf.readBoolean();
        this.canTeleport = buf.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeLong(this.seed);
        buf.writeInt(this.playerX);
        buf.writeInt(this.playerZ);
        buf.writeBoolean(this.legacyBiomeLists);
        buf.writeBoolean(this.canTeleport);
    }

    public static class Handler implements IMessageHandler<PacketOpenPreview, IMessage> {

        @Override
        public IMessage onMessage(PacketOpenPreview message, MessageContext ctx) {
            RWG.proxy.openInGamePreview(
                message.seed,
                message.playerX,
                message.playerZ,
                message.legacyBiomeLists,
                message.canTeleport);
            return null;
        }
    }
}
