package com.marrybye.rwg.network;

import net.minecraft.entity.player.EntityPlayerMP;

import com.marrybye.rwg.metrics.MetricsRegistry;
import com.marrybye.rwg.metrics.MetricsSnapshot;
import com.marrybye.rwg.server.ServerTasks;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/** Client-to-server control packet for the effectiveness recording session (query, start, stop). */
public class PacketRequestEffectiveness implements IMessage {

    public static final byte ACTION_QUERY = 0;
    public static final byte ACTION_START = 1;
    public static final byte ACTION_STOP = 2;

    public byte action;

    public PacketRequestEffectiveness() {
        this.action = ACTION_QUERY;
    }

    public PacketRequestEffectiveness(byte action) {
        this.action = action;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.action = buf.readByte();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeByte(this.action);
    }

    public static class Handler implements IMessageHandler<PacketRequestEffectiveness, IMessage> {

        @Override
        public IMessage onMessage(final PacketRequestEffectiveness message, final MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            if (player == null || !player.canCommandSenderUseCommand(2, "rwg_effectiveness")) {
                return null;
            }
            ServerTasks.schedule(new Runnable() {

                @Override
                public void run() {
                    if (player.playerNetServerHandler == null) {
                        return;
                    }
                    if (message.action == ACTION_START) {
                        MetricsRegistry.startSession();
                        RwgNetwork.CHANNEL
                            .sendTo(new PacketOpenEffectiveness(true, 0L, MetricsSnapshot.empty()), player);
                    } else if (message.action == ACTION_STOP) {
                        MetricsSnapshot snap = MetricsRegistry.stopSession();
                        RwgNetwork.CHANNEL.sendTo(
                            new PacketOpenEffectiveness(false, MetricsRegistry.currentDurationMs(), snap),
                            player);
                    } else {
                        RwgNetwork.CHANNEL.sendTo(
                            new PacketOpenEffectiveness(
                                MetricsRegistry.isRecording(),
                                MetricsRegistry.currentDurationMs(),
                                MetricsRegistry.lastCompletedSnapshot()),
                            player);
                    }
                }
            });
            return null;
        }
    }
}
