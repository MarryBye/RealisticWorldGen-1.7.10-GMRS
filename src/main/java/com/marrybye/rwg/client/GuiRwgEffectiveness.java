package com.marrybye.rwg.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import com.marrybye.rwg.metrics.GenPhase;
import com.marrybye.rwg.metrics.MetricsRegistry;
import com.marrybye.rwg.metrics.MetricsSnapshot;
import com.marrybye.rwg.metrics.TickBucket;
import com.marrybye.rwg.network.PacketRequestEffectiveness;
import com.marrybye.rwg.network.RwgNetwork;

/**
 * Per-dimension performance screen opened by {@code /rwg_effectiveness}.
 *
 * <p>
 * Uses the same dark panel styling as {@link GuiRwgPreview}. Profiling runs strictly between clicking Start and Stop so
 * there is zero background cost during normal play. Long fields wrap across multiple lines inside a scrollable
 * viewport.
 */
public class GuiRwgEffectiveness extends GuiScreen {

    private static final int BTN_START_STOP = 1;
    private static final int BTN_PREV = 2;
    private static final int BTN_NEXT = 3;
    private static final int BTN_CLOSE = 4;

    private static final int COLOR_BG_PANEL = 0xCC101010;
    private static final int COLOR_BORDER = 0xFF555555;
    private static final int COLOR_DIVIDER = 0xFF3A3A3A;
    private static final int COLOR_BAR_BG = 0xFF282828;
    private static final int COLOR_BAR_FILL = 0xFF55CC88;
    private static final int COLOR_BAR_WARN = 0xFFE0A030;
    private static final int COLOR_BAR_CRIT = 0xFFE05555;
    private static final int COLOR_TITLE = 0xFFFFFFFF;
    private static final int COLOR_ACCENT = 0xFF70D0FF;
    private static final int COLOR_LABEL = 0xFFB8B8B8;
    private static final int COLOR_VALUE = 0xFFF0F0F0;
    private static final int COLOR_MUTED = 0xFF909090;

    private boolean recording;
    private long durationMs;
    private long clientRecordingBaseMs;
    private MetricsSnapshot snapshot;
    private int dimensionIndex;
    private int scrollOffset;
    private int maxScroll;

    private long lastFrameNanos;
    private double frameMs;

    private GuiButton startStopButton;
    private GuiButton prevButton;
    private GuiButton nextButton;

    public GuiRwgEffectiveness(boolean recording, long durationMs, MetricsSnapshot snapshot) {
        this.recording = recording;
        this.durationMs = durationMs;
        this.clientRecordingBaseMs = System.currentTimeMillis() - durationMs;
        this.snapshot = snapshot == null ? MetricsSnapshot.empty() : snapshot;
    }

    public void updateState(boolean recording, long durationMs, MetricsSnapshot updated) {
        this.recording = recording;
        this.durationMs = durationMs;
        this.clientRecordingBaseMs = System.currentTimeMillis() - durationMs;
        if (updated != null) {
            this.snapshot = updated;
            clampIndex();
        }
        this.scrollOffset = 0;
        refreshButtons();
    }

    @Override
    @SuppressWarnings("unchecked")
    public void initGui() {
        this.buttonList.clear();
        int center = this.width / 2;
        int btnY = this.height - 26;
        startStopButton = new GuiButton(BTN_START_STOP, center - 150, btnY, 96, 20, "");
        prevButton = new GuiButton(BTN_PREV, center - 48, btnY, 22, 20, "<");
        nextButton = new GuiButton(BTN_NEXT, center - 22, btnY, 22, 20, ">");
        GuiButton closeBtn = new GuiButton(BTN_CLOSE, center + 10, btnY, 140, 20, I18n.format("rwg.eff.close"));
        this.buttonList.add(startStopButton);
        this.buttonList.add(prevButton);
        this.buttonList.add(nextButton);
        this.buttonList.add(closeBtn);
        refreshButtons();
    }

    private void refreshButtons() {
        if (startStopButton != null) {
            startStopButton.displayString = I18n.format(recording ? "rwg.eff.stop" : "rwg.eff.start");
        }
        boolean hasDims = !recording && snapshot != null && snapshot.dimensions.size() > 1;
        if (prevButton != null) {
            prevButton.enabled = hasDims;
        }
        if (nextButton != null) {
            nextButton.enabled = hasDims;
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (!button.enabled) {
            return;
        }
        switch (button.id) {
            case BTN_START_STOP:
                byte action = recording ? PacketRequestEffectiveness.ACTION_STOP
                    : PacketRequestEffectiveness.ACTION_START;
                RwgNetwork.CHANNEL.sendToServer(new PacketRequestEffectiveness(action));
                break;
            case BTN_PREV:
                dimensionIndex--;
                clampIndex();
                scrollOffset = 0;
                break;
            case BTN_NEXT:
                dimensionIndex++;
                clampIndex();
                scrollOffset = 0;
                break;
            case BTN_CLOSE:
                mc.displayGuiScreen(null);
                break;
            default:
                break;
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_LEFT && !recording) {
            dimensionIndex--;
            clampIndex();
            scrollOffset = 0;
        } else if (keyCode == Keyboard.KEY_RIGHT && !recording) {
            dimensionIndex++;
            clampIndex();
            scrollOffset = 0;
        } else if (keyCode == Keyboard.KEY_UP) {
            scrollOffset = Math.max(0, scrollOffset - 18);
        } else if (keyCode == Keyboard.KEY_DOWN) {
            scrollOffset = Math.min(maxScroll, scrollOffset + 18);
        } else {
            super.keyTyped(typedChar, keyCode);
        }
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0 && maxScroll > 0) {
            scrollOffset += (wheel > 0 ? -24 : 24);
            if (scrollOffset < 0) scrollOffset = 0;
            if (scrollOffset > maxScroll) scrollOffset = maxScroll;
        }
    }

    private void clampIndex() {
        int size = snapshot.dimensions.size();
        if (size <= 0) {
            dimensionIndex = 0;
            return;
        }
        if (dimensionIndex < 0) {
            dimensionIndex = size - 1;
        } else if (dimensionIndex >= size) {
            dimensionIndex = 0;
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        long now = System.nanoTime();
        if (lastFrameNanos > 0L) {
            double sample = (now - lastFrameNanos) / 1_000_000.0D;
            if (sample > 0.0D && sample < 2000.0D) {
                frameMs = frameMs <= 0.0D ? sample : frameMs * 0.92D + sample * 0.08D;
            }
        }
        lastFrameNanos = now;

        drawDefaultBackground();

        int panelW = Math.min(540, this.width - 20);
        int panelH = Math.max(120, this.height - 46);
        int left = (this.width - panelW) / 2;
        int top = 10;

        // Outer frame matching GuiRwgPreview style.
        drawRect(left, top, left + panelW, top + panelH, COLOR_BG_PANEL);
        drawBorder(left, top, panelW, panelH, COLOR_BORDER);

        // Header bar.
        String title = I18n.format("rwg.eff.title");
        fontRendererObj.drawStringWithShadow(title, left + 10, top + 8, COLOR_TITLE);

        long displayMs = recording ? Math.max(0L, System.currentTimeMillis() - clientRecordingBaseMs) : durationMs;
        String statusText;
        int statusColor;
        if (recording) {
            statusText = I18n.format("rwg.eff.status.recording", format1(displayMs / 1000.0D));
            statusColor = COLOR_BAR_FILL;
        } else if (!snapshot.dimensions.isEmpty()) {
            statusText = I18n.format("rwg.eff.status.done", format1(displayMs / 1000.0D));
            statusColor = COLOR_ACCENT;
        } else {
            statusText = I18n.format("rwg.eff.status.idle");
            statusColor = COLOR_MUTED;
        }
        int statusW = fontRendererObj.getStringWidth(statusText);
        fontRendererObj.drawStringWithShadow(statusText, left + panelW - statusW - 10, top + 8, statusColor);

        drawRect(left + 6, top + 21, left + panelW - 6, top + 22, COLOR_DIVIDER);

        int contentTop = top + 26;
        int contentBottom = top + panelH - 8;
        int contentH = Math.max(40, contentBottom - contentTop);

        if (recording) {
            drawCenteredLines(
                left + 14,
                contentTop + 20,
                panelW - 28,
                I18n.format("rwg.eff.recording.help"),
                COLOR_VALUE);
            maxScroll = 0;
            scrollOffset = 0;
        } else if (snapshot.dimensions.isEmpty()) {
            drawCenteredLines(left + 14, contentTop + 20, panelW - 28, I18n.format("rwg.eff.idle.help"), COLOR_LABEL);
            maxScroll = 0;
            scrollOffset = 0;
        } else {
            clampIndex();
            MetricsSnapshot.DimensionEntry entry = snapshot.dimensions.get(dimensionIndex);

            String dimTitle = I18n.format("rwg.eff.dim", entry.name, Integer.valueOf(entry.dimensionId));
            fontRendererObj.drawStringWithShadow(dimTitle, left + 10, contentTop, COLOR_ACCENT);
            String pageStr = (dimensionIndex + 1) + "/" + snapshot.dimensions.size();
            fontRendererObj.drawString(
                pageStr,
                left + panelW - fontRendererObj.getStringWidth(pageStr) - 10,
                contentTop,
                COLOR_MUTED);

            int bodyTop = contentTop + 14;
            int bodyH = Math.max(20, contentBottom - bodyTop);
            int innerW = panelW - 24;
            int colGap = 14;
            int colW = (innerW - colGap) / 2;

            List<RenderLine> leftCol = buildServerColumn(entry, colW);
            List<RenderLine> rightCol = buildGenerationColumn(entry, colW);
            int totalH = Math.max(measureHeight(leftCol), measureHeight(rightCol));
            maxScroll = Math.max(0, totalH - bodyH);
            if (scrollOffset > maxScroll) scrollOffset = maxScroll;

            drawColumn(leftCol, left + 10, bodyTop, bodyTop, contentBottom, colW, scrollOffset);
            drawColumn(rightCol, left + 10 + colW + colGap, bodyTop, bodyTop, contentBottom, colW, scrollOffset);

            if (maxScroll > 0) {
                int barX = left + panelW - 7;
                int thumbH = Math.max(16, bodyH * bodyH / Math.max(1, totalH));
                int thumbY = bodyTop + (bodyH - thumbH) * scrollOffset / maxScroll;
                drawRect(barX, bodyTop, barX + 3, contentBottom, COLOR_BAR_BG);
                drawRect(barX, thumbY, barX + 3, thumbY + thumbH, COLOR_BORDER);
            }
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawBorder(int x, int y, int w, int h, int color) {
        drawRect(x, y, x + w, y + 1, color);
        drawRect(x, y + h - 1, x + w, y + h, color);
        drawRect(x, y, x + 1, y + h, color);
        drawRect(x + w - 1, y, x + w, y + h, color);
    }

    @SuppressWarnings("unchecked")
    private void drawCenteredLines(int x, int y, int width, String text, int color) {
        List<String> lines = fontRendererObj.listFormattedStringToWidth(text, width);
        int curY = y;
        for (String line : lines) {
            fontRendererObj.drawStringWithShadow(line, x, curY, color);
            curY += 11;
        }
    }

    private List<RenderLine> buildServerColumn(MetricsSnapshot.DimensionEntry entry, int colW) {
        List<RenderLine> lines = new ArrayList<RenderLine>();
        lines.add(RenderLine.section(I18n.format("rwg.eff.server")));
        lines
            .add(RenderLine.metric(I18n.format("rwg.eff.duration"), format1(durationMs / 1000.0D) + " s", 0.0D, false));
        lines.add(RenderLine.metric(I18n.format("rwg.eff.ticks"), Long.toString(entry.ticks), 0.0D, false));
        lines.add(RenderLine.metric(I18n.format("rwg.eff.tps"), format1(entry.tps), entry.tps / 20.0D, false));
        lines.add(
            RenderLine.metric(
                I18n.format("rwg.eff.tick.avg"),
                format1(entry.tickAvgMs) + " ms",
                Math.min(1.0D, entry.tickAvgMs / 50.0D),
                true));
        lines.add(
            RenderLine.metric(
                I18n.format("rwg.eff.tick.max"),
                format1(entry.tickMaxMs) + " ms",
                Math.min(1.0D, entry.tickMaxMs / 100.0D),
                true));
        lines.add(
            RenderLine.multiline(
                I18n.format("rwg.eff.entities"),
                entry.entities + " / " + entry.mobs + " / " + entry.items + " / " + entry.experience,
                colW,
                fontRendererObj));
        lines.add(
            RenderLine.multiline(
                I18n.format("rwg.eff.entity.types"),
                entry.entitySummary == null || entry.entitySummary.isEmpty() ? I18n.format("rwg.eff.no.data")
                    : entry.entitySummary,
                colW,
                fontRendererObj));
        lines.add(
            RenderLine.metric(
                I18n.format("rwg.eff.spawns"),
                format1(entry.spawnsPerMinute),
                Math.min(1.0D, entry.spawnsPerMinute / 200.0D),
                true));
        lines.add(
            RenderLine.metric(
                I18n.format("rwg.eff.chunks"),
                format1(entry.chunksPerMinute),
                Math.min(1.0D, entry.chunksPerMinute / 120.0D),
                true));

        lines.add(RenderLine.spacer(5));
        lines.add(RenderLine.section(I18n.format("rwg.eff.client")));
        double fps = frameMs <= 0.01D ? 0.0D : 1000.0D / frameMs;
        lines.add(RenderLine.metric(I18n.format("rwg.eff.fps"), format1(fps), Math.min(1.0D, fps / 120.0D), false));
        lines.add(
            RenderLine
                .metric(I18n.format("rwg.eff.frame"), format1(frameMs) + " ms", Math.min(1.0D, frameMs / 50.0D), true));
        double meshLoad = MetricsRegistry.meshLoad() * 100.0D;
        int meshThreads = MetricsRegistry.meshThreads();
        lines.add(
            RenderLine.metric(
                I18n.format("rwg.eff.mesh"),
                format1(meshLoad) + "% (" + meshThreads + ")",
                meshLoad / 100.0D,
                true));
        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
        long maxMb = Math.max(1L, rt.maxMemory() / (1024L * 1024L));
        lines.add(
            RenderLine
                .metric(I18n.format("rwg.eff.heap"), usedMb + " / " + maxMb + " MB", (double) usedMb / maxMb, true));
        long gcCount = MetricsRegistry.gcCountSinceReset();
        long gcMs = MetricsRegistry.gcTimeMsSinceReset();
        lines.add(
            RenderLine.metric(
                I18n.format("rwg.eff.gc"),
                gcCount + " (" + gcMs + " ms)",
                Math.min(1.0D, gcMs / 2000.0D),
                true));
        String spikeText = (entry.lastSpike == null || entry.lastSpike.isEmpty()) ? I18n.format("rwg.eff.no.data")
            : entry.lastSpike;
        lines.add(RenderLine.multiline(I18n.format("rwg.eff.spike"), spikeText, colW, fontRendererObj));
        return lines;
    }

    private List<RenderLine> buildGenerationColumn(MetricsSnapshot.DimensionEntry entry, int colW) {
        List<RenderLine> lines = new ArrayList<RenderLine>();
        lines.add(RenderLine.section(I18n.format("rwg.eff.generation")));
        lines.add(phaseLine(entry, GenPhase.NOISE, "rwg.eff.phase.noise"));
        lines.add(phaseLine(entry, GenPhase.TERRAIN, "rwg.eff.phase.terrain"));
        lines.add(phaseLine(entry, GenPhase.SURFACE, "rwg.eff.phase.surface"));
        lines.add(phaseLine(entry, GenPhase.CAVES, "rwg.eff.phase.caves"));
        lines.add(phaseLine(entry, GenPhase.STRUCTURES, "rwg.eff.phase.structures"));
        lines.add(phaseLine(entry, GenPhase.SKYLIGHT, "rwg.eff.phase.skylight"));
        lines.add(phaseLine(entry, GenPhase.POPULATE, "rwg.eff.phase.populate"));
        lines.add(phaseLine(entry, GenPhase.TOTAL, "rwg.eff.phase.total"));

        lines.add(RenderLine.spacer(5));
        lines.add(RenderLine.section(I18n.format("rwg.eff.profile")));
        lines.add(bucketLine(entry, TickBucket.CHUNK_GEN, "rwg.eff.bucket.chunkgen"));
        lines.add(bucketLine(entry, TickBucket.LIGHT, "rwg.eff.bucket.light"));
        lines.add(bucketLine(entry, TickBucket.ENTITY, "rwg.eff.bucket.entity"));
        lines.add(bucketLine(entry, TickBucket.SPAWN, "rwg.eff.bucket.spawn"));
        lines.add(bucketLine(entry, TickBucket.IO, "rwg.eff.bucket.io"));
        lines.add(bucketLine(entry, TickBucket.NEORISM, "rwg.eff.bucket.neorism"));
        lines.add(bucketLine(entry, TickBucket.OTHER, "rwg.eff.bucket.other"));
        return lines;
    }

    private RenderLine phaseLine(MetricsSnapshot.DimensionEntry entry, GenPhase phase, String key) {
        double value = entry.phaseAvgMs[phase.ordinal()];
        long count = entry.phaseCount[phase.ordinal()];
        String text = count == 0L ? I18n.format("rwg.eff.no.data") : format1(value) + " ms (" + count + ")";
        double fraction = phase == GenPhase.TOTAL ? Math.min(1.0D, value / 50.0D) : Math.min(1.0D, value / 20.0D);
        return RenderLine.metric(I18n.format(key), text, count == 0L ? 0.0D : fraction, true);
    }

    private RenderLine bucketLine(MetricsSnapshot.DimensionEntry entry, TickBucket bucket, String key) {
        long samples = entry.bucketSamples[bucket.ordinal()];
        double share = entry.bucketTotal <= 0L ? 0.0D : (double) samples / (double) entry.bucketTotal;
        String text = entry.bucketTotal <= 0L ? I18n.format("rwg.eff.no.data") : format1(share * 100.0D) + "%";
        return RenderLine.metric(I18n.format(key), text, share, true);
    }

    private static int measureHeight(List<RenderLine> lines) {
        int h = 0;
        for (RenderLine line : lines) {
            h += line.height;
        }
        return h;
    }

    private void drawColumn(List<RenderLine> lines, int x, int startY, int clipTop, int clipBottom, int width,
        int scroll) {
        int y = startY - scroll;
        for (RenderLine line : lines) {
            int nextY = y + line.height;
            if (nextY >= clipTop && y <= clipBottom - 8) {
                line.draw(this, x, y, width, clipTop, clipBottom);
            }
            y = nextY;
        }
    }

    private static String format1(double value) {
        if (value >= 1000.0D) {
            return String.format(Locale.ROOT, "%.0f", value);
        }
        return String.format(Locale.ROOT, "%.1f", value);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private static final class RenderLine {

        final int kind; // 0=section, 1=metric, 2=multiline, 3=spacer
        final String label;
        final String value;
        final List<String> wrapped;
        final double fraction;
        final boolean warnHigh;
        final int height;

        private RenderLine(int kind, String label, String value, List<String> wrapped, double fraction,
            boolean warnHigh, int height) {
            this.kind = kind;
            this.label = label;
            this.value = value;
            this.wrapped = wrapped;
            this.fraction = fraction;
            this.warnHigh = warnHigh;
            this.height = height;
        }

        static RenderLine section(String title) {
            return new RenderLine(0, title, "", null, 0.0D, false, 14);
        }

        static RenderLine metric(String label, String value, double fraction, boolean warnHigh) {
            return new RenderLine(1, label, value, null, fraction, warnHigh, 12);
        }

        @SuppressWarnings("unchecked")
        static RenderLine multiline(String label, String value, int width, net.minecraft.client.gui.FontRenderer font) {
            List<String> wrapped = font.listFormattedStringToWidth(value == null ? "" : value, Math.max(40, width - 4));
            int h = 11 + Math.max(1, wrapped.size()) * 9 + 3;
            return new RenderLine(2, label, value, wrapped, 0.0D, false, h);
        }

        static RenderLine spacer(int h) {
            return new RenderLine(3, "", "", null, 0.0D, false, h);
        }

        void draw(GuiRwgEffectiveness gui, int x, int y, int width, int clipTop, int clipBottom) {
            if (kind == 0) {
                if (y >= clipTop && y + 11 <= clipBottom) {
                    gui.fontRendererObj.drawStringWithShadow(label, x, y, COLOR_ACCENT);
                    drawRect(x, y + 10, x + width, y + 11, COLOR_DIVIDER);
                }
            } else if (kind == 1) {
                if (y >= clipTop && y + 10 <= clipBottom) {
                    int valW = gui.fontRendererObj.getStringWidth(value);
                    int maxLabelW = Math.max(10, width - valW - 6);
                    String trimmed = gui.fontRendererObj.trimStringToWidth(label, maxLabelW);
                    gui.fontRendererObj.drawString(trimmed, x, y, COLOR_LABEL);
                    gui.fontRendererObj.drawString(value, x + width - valW, y, COLOR_VALUE);
                    double clamped = Math.max(0.0D, Math.min(1.0D, fraction));
                    int barY = y + 9;
                    drawRect(x, barY, x + width, barY + 1, COLOR_BAR_BG);
                    if (clamped > 0.0D) {
                        int fillColor = COLOR_BAR_FILL;
                        if (warnHigh) {
                            fillColor = clamped >= 0.85D ? COLOR_BAR_CRIT
                                : (clamped >= 0.5D ? COLOR_BAR_WARN : COLOR_BAR_FILL);
                        }
                        drawRect(x, barY, x + (int) Math.round(width * clamped), barY + 1, fillColor);
                    }
                }
            } else if (kind == 2) {
                if (y >= clipTop && y + 9 <= clipBottom) {
                    gui.fontRendererObj.drawString(label, x, y, COLOR_LABEL);
                }
                int ly = y + 10;
                if (wrapped != null) {
                    for (String line : wrapped) {
                        if (ly >= clipTop && ly + 9 <= clipBottom) {
                            gui.fontRendererObj.drawString(line, x + 4, ly, COLOR_VALUE);
                        }
                        ly += 9;
                    }
                }
                if (ly + 1 >= clipTop && ly + 2 <= clipBottom) {
                    drawRect(x, ly + 1, x + width, ly + 2, COLOR_BAR_BG);
                }
            }
        }
    }
}
