package com.marrybye.rwg.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.StatCollector;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import com.marrybye.mbui.ui.UiBackground;
import com.marrybye.mbui.ui.UiBreadcrumb;
import com.marrybye.mbui.ui.UiButton;
import com.marrybye.mbui.ui.UiComponent;
import com.marrybye.mbui.ui.UiIcons;
import com.marrybye.mbui.ui.UiMetricRow;
import com.marrybye.mbui.ui.UiPanel;
import com.marrybye.mbui.ui.UiScrollList;
import com.marrybye.mbui.ui.UiText;
import com.marrybye.mbui.ui.UiTheme;
import com.marrybye.rwg.metrics.GenPhase;
import com.marrybye.rwg.metrics.MetricsRegistry;
import com.marrybye.rwg.metrics.MetricsSnapshot;
import com.marrybye.rwg.metrics.TickBucket;
import com.marrybye.rwg.network.PacketRequestEffectiveness;
import com.marrybye.rwg.network.RwgNetwork;

/**
 * Per-dimension performance screen opened by {@code /rwg_effectiveness}, composed from MBUI components. Profiling
 * runs strictly between Start and Stop; Stop saves a text report in the game/server logs directory and Save report
 * writes the last completed snapshot again.
 */
public class GuiRwgEffectiveness extends GuiScreen {

    private static final String[] PHASE_KEYS = { "rwg.eff.phase.noise", "rwg.eff.phase.terrain",
        "rwg.eff.phase.surface", "rwg.eff.phase.caves", "rwg.eff.phase.structures", "rwg.eff.phase.skylight",
        "rwg.eff.phase.populate", "rwg.eff.phase.total" };

    private static final String[] BUCKET_KEYS = { "rwg.eff.bucket.chunkgen", "rwg.eff.bucket.light",
        "rwg.eff.bucket.entity", "rwg.eff.bucket.spawn", "rwg.eff.bucket.io", "rwg.eff.bucket.neorism",
        "rwg.eff.bucket.worldtick", "rwg.eff.bucket.other" };

    private boolean recording;
    private long durationMs;
    private long clientRecordingBaseMs;
    private MetricsSnapshot snapshot;
    private String reportPath = "";
    private int dimensionIndex;
    private boolean compactLayout;
    private boolean showingData;
    private long lastRowsRefreshMs;

    private long lastFrameNanos;
    private double frameMs;

    private final UiBackground background = new UiBackground();
    private final UiBreadcrumb breadcrumb = new UiBreadcrumb();
    private final UiPanel leftPanel = new UiPanel();
    private final UiPanel statsPanel = new UiPanel();
    private final UiPanel buildPanel = new UiPanel();
    private final UiPanel helpPanel = new UiPanel();
    private final UiScrollList statsList = new UiScrollList().setRowHeight(18);
    private final UiScrollList buildList = new UiScrollList().setRowHeight(18);
    private final UiText statusText = new UiText("").setShadow(true);
    private final UiText dimLabel = new UiText("").setShadow(true)
        .setColor(UiTheme.TEXT_MUTED);
    private final UiText pageText = new UiText("").setShadow(true)
        .setColor(UiTheme.TEXT_MUTED)
        .setCentered(true);
    private final UiText hintText = new UiText("").setShadow(true)
        .setColor(UiTheme.TEXT_MUTED);
    private final UiText helpText = new UiText("").setShadow(true)
        .setColor(UiTheme.TEXT)
        .setCentered(true);
    private final UiButton prevButton = new UiButton("").setIcon(UiIcons.ARROW_LEFT);
    private final UiButton nextButton = new UiButton("").setIcon(UiIcons.ARROW_RIGHT);
    private final UiButton startStopButton = new UiButton("");
    private final UiButton saveButton = new UiButton("").setIcon(UiIcons.SAVE);
    private final UiButton closeButton = new UiButton("").setIcon(UiIcons.CROSS);

    public GuiRwgEffectiveness(boolean recording, long durationMs, MetricsSnapshot snapshot, String reportPath) {
        this.recording = recording;
        this.durationMs = durationMs;
        this.clientRecordingBaseMs = System.currentTimeMillis() - durationMs;
        this.snapshot = snapshot == null ? MetricsSnapshot.empty() : snapshot;
        this.reportPath = reportPath == null ? "" : reportPath;
    }

    public void updateState(boolean recording, long durationMs, MetricsSnapshot updated, String updatedReportPath) {
        this.recording = recording;
        this.durationMs = durationMs;
        this.clientRecordingBaseMs = System.currentTimeMillis() - durationMs;
        if (updated != null) {
            this.snapshot = updated;
            clampIndex();
        }
        if (updatedReportPath != null) {
            this.reportPath = updatedReportPath;
        }
        if (width > 0) {
            refreshContent(false);
        }
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        int margin = UiTheme.MARGIN;
        int top = 28;
        int bottom = UiTheme.MARGIN;
        int mapGap = 8;

        int maxLeft = Math.max(130, width - margin * 2 - mapGap - 220);
        int leftWidth = Math.min(Math.min(200, maxLeft), Math.max(150, width / 4));
        int rightX = margin + leftWidth + mapGap;
        int rightWidth = Math.max(100, width - margin - rightX);
        int panelHeight = Math.max(80, height - top - bottom);

        background.x = 0;
        background.y = 0;
        background.width = width;
        background.height = height;

        leftPanel.x = margin;
        leftPanel.y = top;
        leftPanel.width = leftWidth;
        leftPanel.height = panelHeight;
        leftPanel.setClip(true);
        leftPanel.setPadding(UiTheme.PANEL_PADDING);
        leftPanel.clearChildren();

        int cx = leftPanel.contentX();
        int cy = leftPanel.contentY();
        int cw = leftPanel.contentWidth();

        statusText.x = cx;
        statusText.y = cy;
        statusText.width = cw;
        statusText.setWrapWidth(cw);
        statusText.height = 12;
        cy += 22;

        dimLabel.x = cx;
        dimLabel.y = cy;
        dimLabel.width = cw;
        dimLabel.height = 10;
        cy += 12;

        prevButton.x = cx;
        prevButton.y = cy;
        prevButton.width = 20;
        prevButton.height = UiTheme.BUTTON_HEIGHT;
        prevButton.setOnPress(() -> changeDimension(-1));
        nextButton.x = cx + cw - 20;
        nextButton.y = cy;
        nextButton.width = 20;
        nextButton.height = UiTheme.BUTTON_HEIGHT;
        nextButton.setOnPress(() -> changeDimension(1));
        pageText.x = cx + 22;
        pageText.y = cy + 6;
        pageText.width = Math.max(0, cw - 44);
        pageText.height = 10;
        cy += 24;

        startStopButton.x = cx;
        startStopButton.y = cy;
        startStopButton.width = cw;
        startStopButton.height = UiTheme.BUTTON_HEIGHT;
        startStopButton.setOnPress(() -> {
            byte action = recording ? PacketRequestEffectiveness.ACTION_STOP : PacketRequestEffectiveness.ACTION_START;
            RwgNetwork.CHANNEL.sendToServer(new PacketRequestEffectiveness(action));
        });
        cy += 24;

        saveButton.x = cx;
        saveButton.y = cy;
        saveButton.width = cw;
        saveButton.height = UiTheme.BUTTON_HEIGHT;
        saveButton.setOnPress(() -> {
            if (!recording && snapshot != null && !snapshot.dimensions.isEmpty()) {
                RwgNetwork.CHANNEL.sendToServer(new PacketRequestEffectiveness(PacketRequestEffectiveness.ACTION_SAVE));
            }
        });
        cy += 24;

        closeButton.x = cx;
        closeButton.y = cy;
        closeButton.width = cw;
        closeButton.height = UiTheme.BUTTON_HEIGHT;
        closeButton.setOnPress(() -> mc.displayGuiScreen(null));
        cy += 24;

        hintText.x = cx;
        hintText.y = cy;
        hintText.width = cw;
        hintText.setWrapWidth(cw);
        hintText.height = 10;
        hintText.visible = cy < leftPanel.y + leftPanel.height - 10;

        leftPanel.add(statusText);
        leftPanel.add(dimLabel);
        leftPanel.add(prevButton);
        leftPanel.add(nextButton);
        leftPanel.add(pageText);
        leftPanel.add(startStopButton);
        leftPanel.add(saveButton);
        leftPanel.add(closeButton);
        leftPanel.add(hintText);

        breadcrumb.x = margin;
        breadcrumb.y = 8;
        breadcrumb.width = Math.max(1, width - margin * 2);
        breadcrumb.height = 12;

        compactLayout = rightWidth < 460;
        statsPanel.setPadding(UiTheme.PANEL_PADDING);
        buildPanel.setPadding(UiTheme.PANEL_PADDING);
        helpPanel.setPadding(UiTheme.PANEL_PADDING);
        statsPanel.clearChildren();
        buildPanel.clearChildren();
        helpPanel.clearChildren();

        if (compactLayout) {
            statsPanel.x = rightX;
            statsPanel.y = top;
            statsPanel.width = rightWidth;
            statsPanel.height = panelHeight;
            statsList.x = statsPanel.contentX();
            statsList.y = statsPanel.contentY();
            statsList.width = statsPanel.contentWidth();
            statsList.height = statsPanel.contentHeight();
            statsPanel.add(statsList);
            buildPanel.visible = false;
        } else {
            int columnWidth = Math.max(80, (rightWidth - mapGap) / 2);
            statsPanel.x = rightX;
            statsPanel.y = top;
            statsPanel.width = columnWidth;
            statsPanel.height = panelHeight;
            statsList.x = statsPanel.contentX();
            statsList.y = statsPanel.contentY();
            statsList.width = statsPanel.contentWidth();
            statsList.height = statsPanel.contentHeight();
            statsPanel.add(statsList);

            buildPanel.x = rightX + columnWidth + mapGap;
            buildPanel.y = top;
            buildPanel.width = Math.max(80, rightWidth - columnWidth - mapGap);
            buildPanel.height = panelHeight;
            buildList.x = buildPanel.contentX();
            buildList.y = buildPanel.contentY();
            buildList.width = buildPanel.contentWidth();
            buildList.height = buildPanel.contentHeight();
            buildPanel.add(buildList);
        }

        helpPanel.x = rightX;
        helpPanel.y = top;
        helpPanel.width = rightWidth;
        helpPanel.height = panelHeight;
        helpPanel.add(helpText);

        refreshContent(true);
    }

    private void changeDimension(int delta) {
        if (recording || snapshot == null || snapshot.dimensions.isEmpty()) {
            return;
        }
        dimensionIndex += delta;
        clampIndex();
        statsList.setScroll(0);
        buildList.setScroll(0);
        refreshContent(false);
    }

    private void clampIndex() {
        int size = snapshot == null ? 0 : snapshot.dimensions.size();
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

    private void refreshContent(boolean resetScroll) {
        showingData = !recording && snapshot != null && !snapshot.dimensions.isEmpty();
        clampIndex();
        if (showingData) {
            if (resetScroll) {
                statsList.setScroll(0);
                buildList.setScroll(0);
            }
            refreshRows();
            statsPanel.visible = true;
            buildPanel.visible = !compactLayout;
            helpPanel.visible = false;
        } else {
            statsPanel.visible = false;
            buildPanel.visible = false;
            helpPanel.visible = true;
            statsList.setChildren(new ArrayList<UiComponent>());
            buildList.setChildren(new ArrayList<UiComponent>());
            helpText.setText(translate(recording ? "rwg.eff.recording.help" : "rwg.eff.idle.help"));
            int width = Math.max(40, helpPanel.contentWidth() - 16);
            helpText.width = width;
            helpText.x = helpPanel.contentX() + 8;
            helpText.setWrapWidth(width);
            helpText.height = Math.max(10, helpText.wrappedHeight());
            helpText.y = helpPanel.y + Math.max(8, (helpPanel.height - helpText.height) / 2);
        }
        refreshButtons();
        updateStatusText();
        updateBreadcrumb();
    }

    private void refreshButtons() {
        startStopButton.setLabel(translate(recording ? "rwg.eff.stop" : "rwg.eff.start"));
        startStopButton.setIcon(recording ? UiIcons.CROSS : UiIcons.ARROW_RIGHT);
        saveButton.setLabel(translate("rwg.eff.save"));
        closeButton.setLabel(translate("rwg.eff.close"));
        boolean hasData = snapshot != null && !snapshot.dimensions.isEmpty();
        boolean canPage = !recording && hasData && snapshot.dimensions.size() > 1;
        prevButton.enabled = canPage;
        nextButton.enabled = canPage;
        saveButton.enabled = !recording && hasData;
        if (showingData) {
            MetricsSnapshot.DimensionEntry entry = snapshot.dimensions.get(dimensionIndex);
            dimLabel.setText(translate("rwg.eff.dim", entry.name, Integer.valueOf(entry.dimensionId)));
            pageText.setText((dimensionIndex + 1) + "/" + snapshot.dimensions.size());
        } else {
            dimLabel.setText("");
            pageText.setText("");
        }
    }

    private void updateStatusText() {
        long displayMs = recording ? Math.max(0L, System.currentTimeMillis() - clientRecordingBaseMs) : durationMs;
        String status;
        int color;
        if (recording) {
            status = translate("rwg.eff.status.recording", format1(displayMs / 1000.0D));
            color = UiTheme.TEXT_ON;
        } else if (snapshot != null && !snapshot.dimensions.isEmpty()) {
            status = translate("rwg.eff.status.done", format1(displayMs / 1000.0D));
            color = UiTheme.TEXT_SELECTED;
        } else {
            status = translate("rwg.eff.status.idle");
            color = UiTheme.TEXT_MUTED;
        }
        statusText.setColor(color);
        statusText.setText(status);
        statusText.height = Math.max(10, statusText.wrappedHeight());
        StringBuilder hint = new StringBuilder();
        if (reportPath != null && !reportPath.isEmpty()) {
            hint.append(translate("rwg.eff.report.path", reportPath))
                .append("\n\n");
        }
        hint.append(translate("rwg.eff.hint"));
        hintText.setText(hint.toString());
        hintText.height = Math.max(10, hintText.wrappedHeight());
    }

    private void updateBreadcrumb() {
        List<UiBreadcrumb.Segment> segments = new ArrayList<UiBreadcrumb.Segment>();
        segments.add(new UiBreadcrumb.Segment(translate("rwg.eff.title"), null));
        if (showingData) {
            MetricsSnapshot.DimensionEntry entry = snapshot.dimensions.get(dimensionIndex);
            segments.add(
                new UiBreadcrumb.Segment(
                    translate("rwg.eff.dim", entry.name, Integer.valueOf(entry.dimensionId)),
                    null));
        }
        breadcrumb.setSegments(segments);
    }

    private void refreshRows() {
        if (!showingData) {
            return;
        }
        clampIndex();
        MetricsSnapshot.DimensionEntry entry = snapshot.dimensions.get(dimensionIndex);
        List<UiComponent> serverRows = buildServerRows(entry);
        List<UiComponent> generationRows = buildGenerationRows(entry);
        if (compactLayout) {
            List<UiComponent> all = new ArrayList<UiComponent>(serverRows);
            all.addAll(generationRows);
            statsList.setChildren(all);
            buildList.setChildren(new ArrayList<UiComponent>());
        } else {
            statsList.setChildren(serverRows);
            buildList.setChildren(generationRows);
        }
        lastRowsRefreshMs = System.currentTimeMillis();
    }

    private List<UiComponent> buildServerRows(MetricsSnapshot.DimensionEntry entry) {
        List<UiComponent> rows = new ArrayList<UiComponent>();
        addSection(rows, translate("rwg.eff.server"));
        addMetric(rows, translate("rwg.eff.duration"), format1(durationMs / 1000.0D) + " s", 0.0D, false, false);
        addMetric(rows, translate("rwg.eff.ticks"), Long.toString(entry.ticks), 0.0D, false, false);
        addMetric(rows, translate("rwg.eff.tps"), format1(entry.tps), entry.tps / 20.0D, false, false);
        addMetric(
            rows,
            translate("rwg.eff.tick.avg"),
            format1(entry.tickAvgMs) + " ms",
            Math.min(1.0D, entry.tickAvgMs / 50.0D),
            true,
            true);
        addMetric(
            rows,
            translate("rwg.eff.tick.max"),
            format1(entry.tickMaxMs) + " ms",
            Math.min(1.0D, entry.tickMaxMs / 100.0D),
            true,
            true);
        addMetric(
            rows,
            translate("rwg.eff.entities"),
            entry.entities + "/" + entry.mobs + "/" + entry.items + "/" + entry.experience,
            0.0D,
            false,
            false);
        addMetric(
            rows,
            translate("rwg.eff.entity.types"),
            entry.entitySummary == null || entry.entitySummary.isEmpty() ? translate("rwg.eff.no.data")
                : entry.entitySummary,
            0.0D,
            false,
            false);
        addMetric(
            rows,
            translate("rwg.eff.spawns"),
            format1(entry.spawnsPerMinute),
            Math.min(1.0D, entry.spawnsPerMinute / 200.0D),
            true,
            true);
        addMetric(
            rows,
            translate("rwg.eff.chunks"),
            format1(entry.chunksPerMinute),
            Math.min(1.0D, entry.chunksPerMinute / 120.0D),
            true,
            true);

        addSection(rows, translate("rwg.eff.client"));
        double fps = frameMs <= 0.01D ? 0.0D : 1000.0D / frameMs;
        addMetric(rows, translate("rwg.eff.fps"), format1(fps), Math.min(1.0D, fps / 120.0D), false, false);
        addMetric(
            rows,
            translate("rwg.eff.frame"),
            format1(frameMs) + " ms",
            Math.min(1.0D, frameMs / 50.0D),
            true,
            true);
        double meshLoad = MetricsRegistry.meshLoad() * 100.0D;
        int meshThreads = MetricsRegistry.meshThreads();
        addMetric(
            rows,
            translate("rwg.eff.mesh"),
            format1(meshLoad) + "% (" + meshThreads + ")",
            meshLoad / 100.0D,
            true,
            true);
        Runtime runtime = Runtime.getRuntime();
        long usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L);
        long maxMb = Math.max(1L, runtime.maxMemory() / (1024L * 1024L));
        addMetric(
            rows,
            translate("rwg.eff.heap"),
            usedMb + "/" + maxMb + " MB",
            (double) usedMb / (double) maxMb,
            true,
            true);
        long gcCount = MetricsRegistry.gcCountSinceReset();
        long gcMs = MetricsRegistry.gcTimeMsSinceReset();
        addMetric(
            rows,
            translate("rwg.eff.gc"),
            gcCount + " (" + gcMs + " ms)",
            Math.min(1.0D, gcMs / 2000.0D),
            true,
            true);
        addMetric(
            rows,
            translate("rwg.eff.spike"),
            entry.lastSpike == null || entry.lastSpike.isEmpty() ? translate("rwg.eff.no.data") : entry.lastSpike,
            0.0D,
            false,
            false);
        return rows;
    }

    private List<UiComponent> buildGenerationRows(MetricsSnapshot.DimensionEntry entry) {
        List<UiComponent> rows = new ArrayList<UiComponent>();
        addSection(rows, translate("rwg.eff.generation"));
        GenPhase[] phases = GenPhase.VALUES;
        for (int i = 0; i < phases.length; i++) {
            GenPhase phase = phases[i];
            String key = i < PHASE_KEYS.length ? PHASE_KEYS[i] : "rwg.eff.no.data";
            double value = entry.phaseAvgMs[phase.ordinal()];
            long count = entry.phaseCount[phase.ordinal()];
            String text = count == 0L ? translate("rwg.eff.no.data") : format1(value) + " ms (" + count + ")";
            double fraction = phase == GenPhase.TOTAL ? Math.min(1.0D, value / 50.0D) : Math.min(1.0D, value / 20.0D);
            addMetric(rows, translate(key), text, count == 0L ? 0.0D : fraction, true, true);
        }
        addSection(rows, translate("rwg.eff.profile"));
        TickBucket[] buckets = TickBucket.VALUES;
        for (int i = 0; i < buckets.length; i++) {
            TickBucket bucket = buckets[i];
            String key = i < BUCKET_KEYS.length ? BUCKET_KEYS[i] : "rwg.eff.no.data";
            long samples = entry.bucketSamples[bucket.ordinal()];
            double share = entry.bucketTotal <= 0L ? 0.0D : (double) samples / (double) entry.bucketTotal;
            String text = entry.bucketTotal <= 0L ? translate("rwg.eff.no.data") : format1(share * 100.0D) + "%";
            addMetric(rows, translate(key), text, share, true, true);
        }
        return rows;
    }

    private static void addSection(List<UiComponent> rows, String title) {
        UiText text = new UiText(title).setShadow(true)
            .setColor(UiTheme.TEXT_SELECTED);
        text.height = 18;
        rows.add(text);
    }

    private static void addMetric(List<UiComponent> rows, String label, String value, double fraction,
        boolean highIsBad, boolean showBar) {
        UiMetricRow row = new UiMetricRow(label).setValue(value)
            .setFraction(fraction)
            .setHighIsBad(highIsBad)
            .setShowBar(showBar);
        row.height = 18;
        rows.add(row);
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

        if (showingData && System.currentTimeMillis() - lastRowsRefreshMs >= 250L) {
            refreshRows();
        }
        updateStatusText();

        background.render(mouseX, mouseY);
        breadcrumb.render(mouseX, mouseY);
        leftPanel.render(mouseX, mouseY);
        if (showingData) {
            statsPanel.render(mouseX, mouseY);
            if (!compactLayout) {
                buildPanel.render(mouseX, mouseY);
            }
        } else {
            helpPanel.render(mouseX, mouseY);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        if (leftPanel.mouseClicked(mouseX, mouseY, button)) {
            return;
        }
        if (showingData) {
            if (statsPanel.mouseClicked(mouseX, mouseY, button)) {
                return;
            }
            if (!compactLayout && buildPanel.mouseClicked(mouseX, mouseY, button)) {
                return;
            }
        } else if (helpPanel.mouseClicked(mouseX, mouseY, button)) {
            return;
        }
        super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void mouseMovedOrUp(int mouseX, int mouseY, int button) {
        leftPanel.mouseReleased(mouseX, mouseY, button);
        statsPanel.mouseReleased(mouseX, mouseY, button);
        buildPanel.mouseReleased(mouseX, mouseY, button);
        helpPanel.mouseReleased(mouseX, mouseY, button);
        super.mouseMovedOrUp(mouseX, mouseY, button);
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0 || !showingData) {
            return;
        }
        int mouseX = Mouse.getEventX() * width / mc.displayWidth;
        int mouseY = height - Mouse.getEventY() * height / mc.displayHeight - 1;
        if (statsList.contains(mouseX, mouseY)) {
            statsList.mouseScrolled(wheel > 0 ? 1 : -1);
        } else if (!compactLayout && buildList.contains(mouseX, mouseY)) {
            buildList.mouseScrolled(wheel > 0 ? 1 : -1);
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
            return;
        }
        if (!recording) {
            if (keyCode == Keyboard.KEY_LEFT) {
                changeDimension(-1);
                return;
            }
            if (keyCode == Keyboard.KEY_RIGHT) {
                changeDimension(1);
                return;
            }
        }
        super.keyTyped(typedChar, keyCode);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private static String format1(double value) {
        if (value >= 1000.0D) {
            return String.format(Locale.ROOT, "%.0f", value);
        }
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String translate(String key) {
        return StatCollector.translateToLocal(key);
    }

    private static String translate(String key, Object... args) {
        return StatCollector.translateToLocalFormatted(key, args);
    }
}
