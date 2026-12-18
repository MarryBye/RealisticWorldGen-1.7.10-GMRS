package com.marrybye.rwg.network;

import java.util.ArrayList;
import java.util.List;

import com.marrybye.rwg.metrics.GenPhase;
import com.marrybye.rwg.metrics.MetricsSnapshot;
import com.marrybye.rwg.metrics.TickBucket;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;
import rwg.RWG;

/** Server-to-client state and snapshot for the effectiveness screen. */
public class PacketOpenEffectiveness implements IMessage {

    public boolean recording;
    public long durationMs;
    public MetricsSnapshot snapshot = MetricsSnapshot.empty();
    public String reportPath = "";

    public PacketOpenEffectiveness() {}

    public PacketOpenEffectiveness(boolean recording, long durationMs, MetricsSnapshot snapshot) {
        this(recording, durationMs, snapshot, "");
    }

    public PacketOpenEffectiveness(boolean recording, long durationMs, MetricsSnapshot snapshot, String reportPath) {
        this.recording = recording;
        this.durationMs = durationMs;
        this.snapshot = snapshot == null ? MetricsSnapshot.empty() : snapshot;
        this.reportPath = reportPath == null ? "" : reportPath;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.recording = buf.readBoolean();
        this.durationMs = buf.readLong();
        this.reportPath = ByteBufUtils.readUTF8String(buf);
        int dims = buf.readInt();
        List<MetricsSnapshot.DimensionEntry> entries = new ArrayList<MetricsSnapshot.DimensionEntry>(dims);
        for (int i = 0; i < dims; i++) {
            MetricsSnapshot.DimensionEntry entry = new MetricsSnapshot.DimensionEntry();
            entry.dimensionId = buf.readInt();
            entry.name = ByteBufUtils.readUTF8String(buf);
            entry.tickAvgMs = buf.readDouble();
            entry.tickMaxMs = buf.readDouble();
            entry.ticks = buf.readLong();
            entry.tps = buf.readDouble();
            entry.entities = buf.readInt();
            entry.mobs = buf.readInt();
            entry.items = buf.readInt();
            entry.experience = buf.readInt();
            entry.entitySummary = ByteBufUtils.readUTF8String(buf);
            entry.spawnsPerMinute = buf.readDouble();
            entry.chunksPerMinute = buf.readDouble();
            entry.phaseAvgMs = new double[GenPhase.VALUES.length];
            entry.phaseCount = new long[GenPhase.VALUES.length];
            for (int phase = 0; phase < GenPhase.VALUES.length; phase++) {
                entry.phaseAvgMs[phase] = buf.readDouble();
                entry.phaseCount[phase] = buf.readLong();
            }
            entry.bucketSamples = new long[TickBucket.VALUES.length];
            for (int bucket = 0; bucket < TickBucket.VALUES.length; bucket++) {
                entry.bucketSamples[bucket] = buf.readLong();
            }
            entry.bucketTotal = buf.readLong();
            entry.lastSpike = ByteBufUtils.readUTF8String(buf);
            entries.add(entry);
        }
        this.snapshot = new MetricsSnapshot(entries);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(this.recording);
        buf.writeLong(this.durationMs);
        ByteBufUtils.writeUTF8String(buf, this.reportPath == null ? "" : this.reportPath);
        int dims = snapshot.dimensions == null ? 0 : snapshot.dimensions.size();
        buf.writeInt(dims);
        for (int i = 0; i < dims; i++) {
            MetricsSnapshot.DimensionEntry entry = snapshot.dimensions.get(i);
            buf.writeInt(entry.dimensionId);
            ByteBufUtils.writeUTF8String(buf, entry.name == null ? "" : entry.name);
            buf.writeDouble(entry.tickAvgMs);
            buf.writeDouble(entry.tickMaxMs);
            buf.writeLong(entry.ticks);
            buf.writeDouble(entry.tps);
            buf.writeInt(entry.entities);
            buf.writeInt(entry.mobs);
            buf.writeInt(entry.items);
            buf.writeInt(entry.experience);
            ByteBufUtils.writeUTF8String(buf, entry.entitySummary == null ? "" : entry.entitySummary);
            buf.writeDouble(entry.spawnsPerMinute);
            buf.writeDouble(entry.chunksPerMinute);
            for (int phase = 0; phase < GenPhase.VALUES.length; phase++) {
                buf.writeDouble(entry.phaseAvgMs[phase]);
                buf.writeLong(entry.phaseCount[phase]);
            }
            for (int bucket = 0; bucket < TickBucket.VALUES.length; bucket++) {
                buf.writeLong(entry.bucketSamples[bucket]);
            }
            buf.writeLong(entry.bucketTotal);
            ByteBufUtils.writeUTF8String(buf, entry.lastSpike == null ? "" : entry.lastSpike);
        }
    }

    public static class Handler implements IMessageHandler<PacketOpenEffectiveness, IMessage> {

        @Override
        public IMessage onMessage(PacketOpenEffectiveness message, MessageContext ctx) {
            RWG.proxy.openEffectiveness(message.recording, message.durationMs, message.snapshot, message.reportPath);
            return null;
        }
    }
}
