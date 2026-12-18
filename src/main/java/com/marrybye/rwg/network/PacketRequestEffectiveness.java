package com.marrybye.rwg.network;

import java.io.File;
import java.io.IOException;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentTranslation;

import org.apache.logging.log4j.Level;

import com.marrybye.rwg.metrics.MetricsRegistry;
import com.marrybye.rwg.metrics.MetricsReportWriter;
import com.marrybye.rwg.metrics.MetricsSnapshot;
import com.marrybye.rwg.server.ServerTasks;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import rwg.RWG;

/** Client-to-server control packet for the effectiveness recording session (query, start, stop, save). */
public class PacketRequestEffectiveness implements IMessage {

    public static final byte ACTION_QUERY = 0;
    public static final byte ACTION_START = 1;
    public static final byte ACTION_STOP = 2;
    public static final byte ACTION_SAVE = 3;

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
                            .sendTo(new PacketOpenEffectiveness(true, 0L, MetricsSnapshot.empty(), ""), player);
                    } else if (message.action == ACTION_STOP) {
                        MetricsSnapshot snap = MetricsRegistry.stopSession();
                        long durationMs = MetricsRegistry.currentDurationMs();
                        String reportPath = saveReport(snap, durationMs);
                        RwgNetwork.CHANNEL
                            .sendTo(new PacketOpenEffectiveness(false, durationMs, snap, reportPath), player);
                        notifyPlayer(player, reportPath, true);
                    } else if (message.action == ACTION_SAVE) {
                        if (MetricsRegistry.isRecording()) {
                            return;
                        }
                        MetricsSnapshot snap = MetricsRegistry.lastCompletedSnapshot();
                        if (snap == null || snap.dimensions.isEmpty()) {
                            notifyPlayer(player, "", false);
                            return;
                        }
                        long durationMs = MetricsRegistry.currentDurationMs();
                        String reportPath = saveReport(snap, durationMs);
                        if (!reportPath.isEmpty()) {
                            RwgNetwork.CHANNEL
                                .sendTo(new PacketOpenEffectiveness(false, durationMs, snap, reportPath), player);
                        }
                        notifyPlayer(player, reportPath, true);
                    } else {
                        RwgNetwork.CHANNEL.sendTo(
                            new PacketOpenEffectiveness(
                                MetricsRegistry.isRecording(),
                                MetricsRegistry.currentDurationMs(),
                                MetricsRegistry.lastCompletedSnapshot(),
                                MetricsRegistry.lastReportPath()),
                            player);
                    }
                }
            });
            return null;
        }

        private static String saveReport(MetricsSnapshot snapshot, long durationMs) {
            try {
                File file = MetricsReportWriter.write(snapshot, durationMs);
                String path = file.getAbsolutePath();
                MetricsRegistry.setLastReportPath(path);
                return path;
            } catch (IOException io) {
                RWG.LOG.log(Level.ERROR, "Failed to save RWG effectiveness report", io);
                return "";
            } catch (Throwable throwable) {
                RWG.LOG.log(Level.ERROR, "Failed to save RWG effectiveness report", throwable);
                return "";
            }
        }

        private static void notifyPlayer(EntityPlayerMP player, String path, boolean stopOrSave) {
            if (player == null || player.playerNetServerHandler == null) {
                return;
            }
            if (path != null && !path.isEmpty()) {
                player.addChatMessage(new ChatComponentTranslation("rwg.eff.report.saved", path));
            } else if (stopOrSave) {
                player.addChatMessage(new ChatComponentTranslation("rwg.eff.report.failed"));
            }
        }
    }
}
