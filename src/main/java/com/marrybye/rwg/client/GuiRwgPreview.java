package com.marrybye.rwg.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiCreateWorld;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeDictionary;

import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import com.marrybye.mbui.ui.UiContextMenu;
import com.marrybye.mbui.ui.UiIcons;
import com.marrybye.rwg.network.PacketPreviewTeleport;
import com.marrybye.rwg.network.RwgNetwork;
import com.marrybye.worldclimatecontroller.api.ClimateBands;
import com.marrybye.worldclimatecontroller.api.WorldClimate;

import cpw.mods.fml.common.Loader;
import rwg.api.RWGBiomes;
import rwg.biomes.realistic.RealisticBiomeBase;
import rwg.biomes.realistic.ocean.RealisticBiomeOcean;
import rwg.config.ConfigRWG;
import rwg.world.ChunkManagerRealistic;

/**
 * Top-down interactive RWG world preview screen opened from {@link GuiCreateWorld}.
 *
 * <p>
 * Generates a real-time biome, 26.4 temperature, and structure preview asynchronously on a worker thread for any seed,
 * area size, and center coordinates. Hovering over any cell shows its exact coordinates, biome, region type, 26.4
 * climate temperature &amp; humidity, and any structures located in that chunk.
 */
public class GuiRwgPreview extends GuiScreen {

    private static final int MAP_RES = 256;
    private static final int MAX_CACHED_SAMPLES = 262144;

    private static final Object CACHE_LOCK = new Object();
    private static long cachedSeed = Long.MIN_VALUE;
    private static long cachedConfigHash = Long.MIN_VALUE;
    private static boolean cachedLegacy = false;
    private static boolean cachedIsland = true;
    private static ChunkManagerRealistic cachedCmr;
    private static Map<Long, CachedSample> sampleCache;

    public static void clearCache() {
        synchronized (CACHE_LOCK) {
            cachedCmr = null;
            sampleCache = null;
            cachedSeed = Long.MIN_VALUE;
            cachedConfigHash = Long.MIN_VALUE;
        }
    }

    private static long previewConfigHash() {
        long h = 0x9E3779B97F4A7C15L;
        int[] values = { ConfigRWG.continentSize, ConfigRWG.islandSize, ConfigRWG.islandSizeScale,
            ConfigRWG.islandDistance, ConfigRWG.islandDensity, ConfigRWG.islandSizeVariation,
            ConfigRWG.islandBiomeCount, ConfigRWG.smallIslandBiomeCount, ConfigRWG.smallIslandDensity,
            ConfigRWG.landCoverage, ConfigRWG.coastWidth, ConfigRWG.oceanDepth, ConfigRWG.seaLevel,
            ConfigRWG.enableIslandWorld ? 1 : 0 };
        for (int value : values) {
            h = (h ^ value) * 0x100000001B3L;
        }
        return h;
    }

    private static ChunkManagerRealistic getOrCreateCache(long seed, boolean legacy, boolean island) {
        long configHash = previewConfigHash();
        synchronized (CACHE_LOCK) {
            if (cachedCmr == null || cachedSeed != seed
                || cachedConfigHash != configHash
                || cachedLegacy != legacy
                || cachedIsland != island) {
                cachedSeed = seed;
                cachedConfigHash = configHash;
                cachedLegacy = legacy;
                cachedIsland = island;
                cachedCmr = new ChunkManagerRealistic(seed, legacy);
                sampleCache = new LinkedHashMap<Long, CachedSample>(65536, 0.75F, true) {

                    @Override
                    protected boolean removeEldestEntry(Map.Entry<Long, CachedSample> eldest) {
                        return size() > MAX_CACHED_SAMPLES;
                    }
                };
            }
            return cachedCmr;
        }
    }

    private static final class CachedSample {

        final BiomeGenBase base;
        final float temp;
        final float hum;
        final byte kind;
        final int band;
        final int biomeRgb;
        final int tempRgb;

        CachedSample(BiomeGenBase base, float temp, float hum, byte kind, int band, int biomeRgb, int tempRgb) {
            this.base = base;
            this.temp = temp;
            this.hum = hum;
            this.kind = kind;
            this.band = band;
            this.biomeRgb = biomeRgb;
            this.tempRgb = tempRgb;
        }
    }

    private static final int BTN_RANDOM = 1;
    private static final int BTN_GENERATE = 2;
    private static final int BTN_MODE = 3;
    private static final int BTN_STRUCTURES = 4;
    private static final int BTN_DONE = 5;
    private static final int BTN_TELEPORT = 6;
    private static final int BTN_RECENTER = 7;

    // Structure placement constants matching AquaAcrobatics (26.4) & vanilla 1.7.10.
    private static final int SHIP_SPACING = 24;
    private static final int SHIP_SEP = 4;
    private static final int SHIP_SALT = 165745295;

    private static final int RUIN_SPACING = 20;
    private static final int RUIN_SEP = 8;
    private static final int RUIN_SALT = 14357621;

    private static final int MON_SPACING = 32;
    private static final int MON_SEP = 5;
    private static final int MON_SALT = 10387313;

    private static final int VILLAGE_SPACING = 32;
    private static final int VILLAGE_SEP = 8;
    private static final int VILLAGE_SALT = 10387312;

    private static final int SCATTER_SPACING = 32;
    private static final int SCATTER_SEP = 8;
    private static final int SCATTER_SALT = 14357617;

    private final GuiCreateWorld parent;
    private final boolean inGame;
    private final boolean legacyOverride;
    private final boolean canTeleport;
    private final int playerX;
    private final int playerZ;

    private GuiTextField seedField;
    private GuiTextField sizeField;
    private GuiTextField centerXField;
    private GuiTextField centerZField;

    private GuiButton modeButton;
    private GuiButton structuresButton;
    private GuiButton generateButton;
    private GuiButton teleportButton;
    private GuiButton recenterButton;

    private String seedText = "";
    private int areaSize = 4096;
    private int centerX = 0;
    private int centerZ = 0;
    private boolean hasSelection = false;
    private int selectedX = 0;
    private int selectedZ = 0;
    private final UiContextMenu contextMenu = new UiContextMenu();
    private boolean temperatureMode = false;
    private boolean showStructures = true;

    private DynamicTexture mapTexture;
    private ResourceLocation mapResource;
    private boolean textureDirty = false;

    private final AtomicInteger generationSeq = new AtomicInteger(0);
    private volatile PreviewResult currentResult;
    private volatile int progressPercent = 0;
    private volatile boolean generating = false;

    private int mapX;
    private int mapY;
    private int mapDrawSize;
    private int panelWidth;

    public GuiRwgPreview(GuiCreateWorld parent) {
        this.parent = parent;
        this.inGame = false;
        this.legacyOverride = !ConfigRWG.fixedBiomeListsForNewWorlds;
        this.canTeleport = false;
        this.playerX = 0;
        this.playerZ = 0;
        String initial = RwgCreateWorldHook.readSeedText(parent);
        if (initial == null || initial.trim()
            .isEmpty()) {
            this.seedText = Long.toString(new Random().nextLong());
        } else {
            this.seedText = initial.trim();
        }
    }

    /** In-game preview opened via {@code /rwg_preview}, centered on the player with chunk selection and teleport. */
    public GuiRwgPreview(long seed, int playerX, int playerZ, boolean legacyBiomeLists, boolean canTeleport) {
        this.parent = null;
        this.inGame = true;
        this.legacyOverride = legacyBiomeLists;
        this.canTeleport = canTeleport;
        this.playerX = playerX;
        this.playerZ = playerZ;
        this.seedText = Long.toString(seed);
        this.centerX = playerX;
        this.centerZ = playerZ;
        this.selectedX = playerX;
        this.selectedZ = playerZ;
        this.hasSelection = true;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        this.buttonList.clear();

        panelWidth = 148;
        int left = 12;
        int fieldW = panelWidth - 16;

        seedField = new GuiTextField(fontRendererObj, left, 38, fieldW, 18);
        seedField.setMaxStringLength(32);
        seedField.setText(seedText);
        seedField.setEnabled(!inGame);

        int yCursor = inGame ? 62 : 94;
        if (!inGame) {
            buttonList.add(new GuiButton(BTN_RANDOM, left, 60, fieldW, 18, I18n.format("rwg.preview.random")));
        }

        sizeField = new GuiTextField(fontRendererObj, left, yCursor, fieldW, 18);
        sizeField.setMaxStringLength(6);
        sizeField.setText(Integer.toString(areaSize));

        int halfW = (fieldW - 6) / 2;
        centerXField = new GuiTextField(fontRendererObj, left, yCursor + 36, halfW, 18);
        centerXField.setMaxStringLength(8);
        centerXField.setText(Integer.toString(centerX));

        centerZField = new GuiTextField(fontRendererObj, left + halfW + 6, yCursor + 36, halfW, 18);
        centerZField.setMaxStringLength(8);
        centerZField.setText(Integer.toString(centerZ));

        generateButton = new GuiButton(
            BTN_GENERATE,
            left,
            yCursor + 62,
            fieldW,
            20,
            I18n.format("rwg.preview.generate"));
        buttonList.add(generateButton);

        modeButton = new GuiButton(BTN_MODE, left, yCursor + 86, fieldW, 20, modeButtonLabel());
        buttonList.add(modeButton);

        structuresButton = new GuiButton(BTN_STRUCTURES, left, yCursor + 110, fieldW, 20, structuresButtonLabel());
        buttonList.add(structuresButton);

        teleportButton = null;
        recenterButton = null;
        if (inGame) {
            teleportButton = new GuiButton(
                BTN_TELEPORT,
                left,
                yCursor + 136,
                fieldW,
                20,
                I18n.format("rwg.preview.teleport"));
            teleportButton.enabled = canTeleport && hasSelection;
            buttonList.add(teleportButton);

            recenterButton = new GuiButton(
                BTN_RECENTER,
                left,
                yCursor + 160,
                fieldW,
                18,
                I18n.format("rwg.preview.recenter"));
            recenterButton.enabled = hasSelection;
            buttonList.add(recenterButton);
        }

        String doneLabel = I18n.format(inGame ? "rwg.preview.close" : "rwg.preview.done");
        buttonList.add(new GuiButton(BTN_DONE, left, height - 30, fieldW, 20, doneLabel));

        int availW = Math.max(96, width - panelWidth - 22);
        int availH = Math.max(96, height - 66);
        mapDrawSize = Math.min(availW, availH);
        mapX = panelWidth + (width - panelWidth - mapDrawSize) / 2;
        mapY = 24 + (availH - mapDrawSize) / 2;

        if (mapTexture == null) {
            mapTexture = new DynamicTexture(MAP_RES, MAP_RES);
            mapResource = mc.getTextureManager()
                .getDynamicTextureLocation("rwg_world_preview", mapTexture);
        }

        if (currentResult == null) {
            startGeneration();
        } else {
            textureDirty = true;
        }
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        contextMenu.close();
        generationSeq.incrementAndGet();
        if (mapResource != null) {
            mc.getTextureManager()
                .deleteTexture(mapResource);
            mapResource = null;
            mapTexture = null;
        }
    }

    private String modeButtonLabel() {
        return I18n.format(temperatureMode ? "rwg.preview.mode.temp" : "rwg.preview.mode.biome");
    }

    private String structuresButtonLabel() {
        return I18n.format(showStructures ? "rwg.preview.structures.on" : "rwg.preview.structures.off");
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (!button.enabled) return;
        switch (button.id) {
            case BTN_RANDOM:
                seedText = Long.toString(new Random().nextLong());
                seedField.setText(seedText);
                startGeneration();
                break;
            case BTN_GENERATE:
                readInputs();
                startGeneration();
                break;
            case BTN_MODE:
                temperatureMode = !temperatureMode;
                modeButton.displayString = modeButtonLabel();
                textureDirty = true;
                break;
            case BTN_STRUCTURES:
                showStructures = !showStructures;
                structuresButton.displayString = structuresButtonLabel();
                textureDirty = true;
                break;
            case BTN_TELEPORT:
                if (inGame && canTeleport && hasSelection) {
                    teleportTo(selectedX, selectedZ);
                }
                break;
            case BTN_RECENTER:
                if (hasSelection) {
                    centerX = selectedX;
                    centerZ = selectedZ;
                    centerXField.setText(Integer.toString(centerX));
                    centerZField.setText(Integer.toString(centerZ));
                    startGeneration();
                }
                break;
            case BTN_DONE:
                if (!inGame) {
                    readInputs();
                    RwgCreateWorldHook.writeSeedText(parent, seedText);
                }
                mc.displayGuiScreen(parent);
                break;
            default:
                break;
        }
    }

    private void readInputs() {
        seedText = seedField.getText()
            .trim();
        areaSize = parseClampedInt(sizeField.getText(), areaSize, 512, 32768);
        sizeField.setText(Integer.toString(areaSize));
        centerX = parseClampedInt(centerXField.getText(), centerX, -1000000, 1000000);
        centerXField.setText(Integer.toString(centerX));
        centerZ = parseClampedInt(centerZField.getText(), centerZ, -1000000, 1000000);
        centerZField.setText(Integer.toString(centerZ));
    }

    private static int parseClampedInt(String text, int fallback, int min, int max) {
        try {
            int val = Integer.parseInt(text.trim());
            return Math.max(min, Math.min(max, val));
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private static long parseSeed(String text) {
        if (text == null || text.isEmpty()) {
            return 0L;
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException ignored) {
            return text.hashCode();
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE && contextMenu.isOpen()) {
            contextMenu.close();
            return;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            if (!inGame) {
                readInputs();
                RwgCreateWorldHook.writeSeedText(parent, seedText);
            }
            mc.displayGuiScreen(parent);
            return;
        }
        if (seedField.textboxKeyTyped(typedChar, keyCode) || sizeField.textboxKeyTyped(typedChar, keyCode)
            || centerXField.textboxKeyTyped(typedChar, keyCode)
            || centerZField.textboxKeyTyped(typedChar, keyCode)) {
            return;
        }
        if (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER) {
            readInputs();
            startGeneration();
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (contextMenu.mouseClicked(mouseX, mouseY, mouseButton)) {
            return;
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
        seedField.mouseClicked(mouseX, mouseY, mouseButton);
        sizeField.mouseClicked(mouseX, mouseY, mouseButton);
        centerXField.mouseClicked(mouseX, mouseY, mouseButton);
        centerZField.mouseClicked(mouseX, mouseY, mouseButton);

        // Map click handling:
        // - In-game (/rwg_preview): left-click selects a chunk, right-click opens the context menu.
        // - Create World preview: left-click recenters on that spot, right-click opens the context menu.
        if (currentResult != null && mouseX >= mapX
            && mouseX < mapX + mapDrawSize
            && mouseY >= mapY
            && mouseY < mapY + mapDrawSize) {
            int px = Math.min(MAP_RES - 1, (int) ((long) (mouseX - mapX) * MAP_RES / mapDrawSize));
            int pz = Math.min(MAP_RES - 1, (int) ((long) (mouseY - mapY) * MAP_RES / mapDrawSize));
            PreviewResult res = currentResult;
            int wx = res.minX + (int) Math.round((px + 0.5D) * res.blocksPerPixel);
            int wz = res.minZ + (int) Math.round((pz + 0.5D) * res.blocksPerPixel);
            if (mouseButton == 1) {
                if (inGame) {
                    selectAt(res, px, pz, wx, wz);
                    openContextMenu(selectedX, selectedZ, mouseX, mouseY);
                } else {
                    openContextMenu(wx, wz, mouseX, mouseY);
                }
            } else if (mouseButton == 0) {
                if (inGame) {
                    selectAt(res, px, pz, wx, wz);
                } else {
                    centerX = wx;
                    centerZ = wz;
                    centerXField.setText(Integer.toString(centerX));
                    centerZField.setText(Integer.toString(centerZ));
                    startGeneration();
                }
            }
        }
    }

    private void selectAt(PreviewResult res, int px, int pz, int wx, int wz) {
        List<StructureMarker> near = findStructuresNearPixel(res, px, pz, wx >> 4, wz >> 4);
        if (!near.isEmpty()) {
            selectedX = near.get(0).worldX;
            selectedZ = near.get(0).worldZ;
        } else {
            selectedX = wx;
            selectedZ = wz;
        }
        hasSelection = true;
        if (teleportButton != null) teleportButton.enabled = canTeleport;
        if (recenterButton != null) recenterButton.enabled = true;
        textureDirty = true;
    }

    private void openContextMenu(final int targetX, final int targetZ, int mouseX, int mouseY) {
        contextMenu.clearItems();
        contextMenu.addItem(I18n.format("rwg.preview.context.copy_coords"), UiIcons.COPY, new Runnable() {

            @Override
            public void run() {
                GuiScreen.setClipboardString(targetX + " " + targetZ);
            }
        });
        contextMenu.addItem(I18n.format("rwg.preview.context.teleport"), UiIcons.TELEPORT, new Runnable() {

            @Override
            public void run() {
                if (inGame && canTeleport) {
                    teleportTo(targetX, targetZ);
                }
            }
        })
            .setEnabled(inGame && canTeleport);
        contextMenu.open(mouseX, mouseY);
    }

    private void teleportTo(int targetX, int targetZ) {
        if (!inGame || !canTeleport) {
            return;
        }
        RwgNetwork.CHANNEL.sendToServer(new PacketPreviewTeleport(targetX, targetZ));
        mc.displayGuiScreen(null);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return !inGame;
    }

    @Override
    public void updateScreen() {
        seedField.updateCursorCounter();
        sizeField.updateCursorCounter();
        centerXField.updateCursorCounter();
        centerZField.updateCursorCounter();
    }

    private void startGeneration() {
        final int seq = generationSeq.incrementAndGet();
        final long seed = parseSeed(seedText);
        final int size = areaSize;
        final int cx = centerX;
        final int cz = centerZ;
        generating = true;
        progressPercent = 0;

        Thread worker = new Thread(() -> {
            PreviewResult res = buildPreview(seed, cx, cz, size, seq);
            if (res != null && generationSeq.get() == seq) {
                currentResult = res;
                textureDirty = true;
                generating = false;
                progressPercent = 100;
            }
        }, "RWG-Preview-Worker");
        worker.setDaemon(true);
        worker.start();
    }

    private PreviewResult buildPreview(long seed, int cX, int cZ, int size, int seq) {
        boolean islandMode = ConfigRWG.enableIslandWorld;
        ChunkManagerRealistic cmr = getOrCreateCache(seed, legacyOverride, islandMode);
        WorldClimate climate = cmr.getClimate();

        int half = size / 2;
        int minX = cX - half;
        int minZ = cZ - half;
        double blocksPerPixel = size / (double) MAP_RES;

        int total = MAP_RES * MAP_RES;
        int[] biomeRgb = new int[total];
        int[] tempRgb = new int[total];
        BiomeGenBase[] biomes = new BiomeGenBase[total];
        float[] temps = new float[total];
        float[] hums = new float[total];
        byte[] regionKinds = new byte[total]; // 0=DeepOcean, 1=Ocean, 2=Coast, 3=Land
        int[] bandCounts = new int[5];
        int oceanPixels = 0;
        float[] scratch = new float[2];

        for (int pz = 0; pz < MAP_RES; pz++) {
            if (generationSeq.get() != seq) return null;
            int wz = minZ + (int) ((pz + 0.5D) * blocksPerPixel);
            int row = pz * MAP_RES;
            for (int px = 0; px < MAP_RES; px++) {
                int wx = minX + (int) ((px + 0.5D) * blocksPerPixel);
                long key = (((long) wx) << 32) | (wz & 0xFFFFFFFFL);
                CachedSample sample;
                synchronized (CACHE_LOCK) {
                    sample = sampleCache != null ? sampleCache.get(key) : null;
                }
                if (sample == null) {
                    float oceanVal = cmr.getOceanValue(wx, wz);
                    RealisticBiomeBase rb = cmr.getBiomeDataAt(wx, wz, oceanVal);
                    BiomeGenBase base = rb.baseBiome;
                    climate.sampleClimate(wx, wz, scratch);
                    float temp = scratch[0];
                    float hum = scratch[1];
                    int band = ClimateBands.temperatureBand(temp);
                    byte kind;
                    if (!islandMode) {
                        kind = 3;
                    } else if (oceanVal < ChunkManagerRealistic.DEEP_OCEAN_MAX) {
                        kind = 0;
                    } else if (oceanVal < ChunkManagerRealistic.SHALLOW_OCEAN_MAX) {
                        kind = 1;
                    } else if (oceanVal <= ChunkManagerRealistic.COAST_MAX) {
                        kind = 2;
                    } else {
                        kind = 3;
                    }
                    sample = new CachedSample(
                        base,
                        temp,
                        hum,
                        kind,
                        band,
                        colorForBiome(rb, base, kind, band),
                        colorForTemperature(temp, kind));
                    synchronized (CACHE_LOCK) {
                        if (sampleCache != null && cachedSeed == seed) {
                            sampleCache.put(key, sample);
                        }
                    }
                }
                bandCounts[sample.band]++;
                if (sample.kind <= 1) {
                    oceanPixels++;
                }

                int idx = row + px;
                biomes[idx] = sample.base;
                temps[idx] = sample.temp;
                hums[idx] = sample.hum;
                regionKinds[idx] = sample.kind;
                biomeRgb[idx] = sample.biomeRgb;
                tempRgb[idx] = sample.tempRgb;
            }
            progressPercent = (pz + 1) * 90 / MAP_RES;
        }

        if (generationSeq.get() != seq) return null;

        List<StructureMarker> markers = scanStructures(cmr, seed, minX, minZ, minX + size, minZ + size, seq);
        if (markers == null || generationSeq.get() != seq) return null;

        Map<Long, List<StructureMarker>> byChunk = new HashMap<>();
        int shipCount = 0;
        int ruinCount = 0;
        int monCount = 0;
        int villageCount = 0;
        int scatterCount = 0;
        for (StructureMarker m : markers) {
            long cKey = (((long) m.chunkX) << 32) | (m.chunkZ & 0xFFFFFFFFL);
            byChunk.computeIfAbsent(cKey, k -> new ArrayList<>(1))
                .add(m);
            switch (m.type) {
                case SHIPWRECK:
                    shipCount++;
                    break;
                case OCEAN_RUINS:
                    ruinCount++;
                    break;
                case MONUMENT:
                    monCount++;
                    break;
                case VILLAGE:
                    villageCount++;
                    break;
                case SCATTERED:
                    scatterCount++;
                    break;
                default:
                    break;
            }
        }

        return new PreviewResult(
            seed,
            minX,
            minZ,
            size,
            blocksPerPixel,
            biomeRgb,
            tempRgb,
            biomes,
            temps,
            hums,
            regionKinds,
            bandCounts,
            oceanPixels,
            markers,
            byChunk,
            shipCount,
            ruinCount,
            monCount,
            villageCount,
            scatterCount);
    }

    private List<StructureMarker> scanStructures(ChunkManagerRealistic cmr, long seed, int minX, int minZ, int maxX,
        int maxZ, int seq) {
        List<StructureMarker> out = new ArrayList<>();
        int minCX = minX >> 4;
        int maxCX = maxX >> 4;
        int minCZ = minZ >> 4;
        int maxCZ = maxZ >> 4;

        boolean hasAqua = Loader.isModLoaded("aquaacrobatics");

        if (hasAqua) {
            // 1. Shipwrecks (spacing=24, separation=4, salt=165745295)
            int rx0 = Math.floorDiv(minCX, SHIP_SPACING);
            int rx1 = Math.floorDiv(maxCX, SHIP_SPACING);
            int rz0 = Math.floorDiv(minCZ, SHIP_SPACING);
            int rz1 = Math.floorDiv(maxCZ, SHIP_SPACING);
            for (int rx = rx0; rx <= rx1; rx++) {
                if (generationSeq.get() != seq) return null;
                for (int rz = rz0; rz <= rz1; rz++) {
                    long rs = (long) rx * 341873128712L + (long) rz * 132897987541L + seed + SHIP_SALT;
                    Random r = new Random(rs);
                    int range = SHIP_SPACING - SHIP_SEP;
                    int ocx = rx * SHIP_SPACING + r.nextInt(range);
                    int ocz = rz * SHIP_SPACING + r.nextInt(range);
                    if (ocx < minCX || ocx > maxCX || ocz < minCZ || ocz > maxCZ) continue;
                    int wx = ocx * 16 + 16;
                    int wz = ocz * 16 + 16;
                    BiomeGenBase b = cmr.getBiomeGenAt(wx, wz);
                    if (isOceanOrBeach(b)) {
                        out.add(new StructureMarker(StructureType.SHIPWRECK, ocx, ocz, wx, wz));
                    }
                }
            }

            // 2. Ocean Ruins (spacing=20, separation=8, salt=14357621)
            rx0 = Math.floorDiv(minCX, RUIN_SPACING);
            rx1 = Math.floorDiv(maxCX, RUIN_SPACING);
            rz0 = Math.floorDiv(minCZ, RUIN_SPACING);
            rz1 = Math.floorDiv(maxCZ, RUIN_SPACING);
            for (int rx = rx0; rx <= rx1; rx++) {
                if (generationSeq.get() != seq) return null;
                for (int rz = rz0; rz <= rz1; rz++) {
                    long rs = (long) rx * 341873128712L + (long) rz * 132897987541L + seed + RUIN_SALT;
                    Random r = new Random(rs);
                    int range = RUIN_SPACING - RUIN_SEP;
                    int ocx = rx * RUIN_SPACING + r.nextInt(range);
                    int ocz = rz * RUIN_SPACING + r.nextInt(range);
                    if (ocx < minCX || ocx > maxCX || ocz < minCZ || ocz > maxCZ) continue;
                    int wx = ocx * 16 + 8;
                    int wz = ocz * 16 + 8;
                    if (isOcean(cmr.getBiomeGenAt(wx, wz))) {
                        out.add(new StructureMarker(StructureType.OCEAN_RUINS, ocx, ocz, wx, wz));
                    }
                }
            }

            // 3. Ocean Monuments (spacing=32, separation=5, salt=10387313)
            rx0 = Math.floorDiv(minCX, MON_SPACING);
            rx1 = Math.floorDiv(maxCX, MON_SPACING);
            rz0 = Math.floorDiv(minCZ, MON_SPACING);
            rz1 = Math.floorDiv(maxCZ, MON_SPACING);
            for (int rx = rx0; rx <= rx1; rx++) {
                if (generationSeq.get() != seq) return null;
                for (int rz = rz0; rz <= rz1; rz++) {
                    long rs = (long) rx * 341873128712L + (long) rz * 132897987541L + seed + MON_SALT;
                    Random r = new Random(rs);
                    int range = MON_SPACING - MON_SEP;
                    int ocx = rx * MON_SPACING + (r.nextInt(range) + r.nextInt(range)) / 2;
                    int ocz = rz * MON_SPACING + (r.nextInt(range) + r.nextInt(range)) / 2;
                    if (ocx < minCX || ocx > maxCX || ocz < minCZ || ocz > maxCZ) continue;
                    int wx = ocx * 16 + 8;
                    int wz = ocz * 16 + 8;
                    BiomeGenBase center = cmr.getBiomeGenAt(wx, wz);
                    if (isDeepOcean(center) && isOcean(cmr.getBiomeGenAt(wx - 29, wz - 29))
                        && isOcean(cmr.getBiomeGenAt(wx + 29, wz - 29))
                        && isOcean(cmr.getBiomeGenAt(wx - 29, wz + 29))
                        && isOcean(cmr.getBiomeGenAt(wx + 29, wz + 29))) {
                        out.add(new StructureMarker(StructureType.MONUMENT, ocx, ocz, wx, wz));
                    }
                }
            }
        }

        // 4. Villages (spacing=32, separation=8, salt=10387312)
        if (ConfigRWG.generateVillages) {
            int rx0 = Math.floorDiv(minCX, VILLAGE_SPACING);
            int rx1 = Math.floorDiv(maxCX, VILLAGE_SPACING);
            int rz0 = Math.floorDiv(minCZ, VILLAGE_SPACING);
            int rz1 = Math.floorDiv(maxCZ, VILLAGE_SPACING);
            for (int rx = rx0; rx <= rx1; rx++) {
                if (generationSeq.get() != seq) return null;
                for (int rz = rz0; rz <= rz1; rz++) {
                    long rs = (long) rx * 341873128712L + (long) rz * 132897987541L + seed + VILLAGE_SALT;
                    Random r = new Random(rs);
                    int range = VILLAGE_SPACING - VILLAGE_SEP;
                    int ocx = rx * VILLAGE_SPACING + r.nextInt(range);
                    int ocz = rz * VILLAGE_SPACING + r.nextInt(range);
                    if (ocx < minCX || ocx > maxCX || ocz < minCZ || ocz > maxCZ) continue;
                    int wx = ocx * 16 + 8;
                    int wz = ocz * 16 + 8;
                    if (cmr.areBiomesViable(wx, wz, 0, null)) {
                        out.add(new StructureMarker(StructureType.VILLAGE, ocx, ocz, wx, wz));
                    }
                }
            }
        }

        // 5. Scattered Features / Temples / Witch Huts (spacing=32, separation=8, salt=14357617)
        int rx0 = Math.floorDiv(minCX, SCATTER_SPACING);
        int rx1 = Math.floorDiv(maxCX, SCATTER_SPACING);
        int rz0 = Math.floorDiv(minCZ, SCATTER_SPACING);
        int rz1 = Math.floorDiv(maxCZ, SCATTER_SPACING);
        for (int rx = rx0; rx <= rx1; rx++) {
            if (generationSeq.get() != seq) return null;
            for (int rz = rz0; rz <= rz1; rz++) {
                long rs = (long) rx * 341873128712L + (long) rz * 132897987541L + seed + SCATTER_SALT;
                Random r = new Random(rs);
                int range = SCATTER_SPACING - SCATTER_SEP;
                int ocx = rx * SCATTER_SPACING + r.nextInt(range);
                int ocz = rz * SCATTER_SPACING + r.nextInt(range);
                if (ocx < minCX || ocx > maxCX || ocz < minCZ || ocz > maxCZ) continue;
                int wx = ocx * 16 + 8;
                int wz = ocz * 16 + 8;
                BiomeGenBase b = cmr.getBiomeGenAt(wx, wz);
                if (b != null && !isOcean(b)
                    && (b == RWGBiomes.baseHotDesert || b == RWGBiomes.baseJungle
                        || b == BiomeGenBase.desert
                        || b == BiomeGenBase.jungle
                        || b == BiomeGenBase.swampland
                        || BiomeDictionary.isBiomeOfType(b, BiomeDictionary.Type.SANDY)
                        || BiomeDictionary.isBiomeOfType(b, BiomeDictionary.Type.JUNGLE)
                        || BiomeDictionary.isBiomeOfType(b, BiomeDictionary.Type.SWAMP))) {
                    out.add(new StructureMarker(StructureType.SCATTERED, ocx, ocz, wx, wz));
                }
            }
        }

        return out;
    }

    private static boolean isOcean(BiomeGenBase b) {
        if (b == null) return false;
        if (b == BiomeGenBase.ocean || b == BiomeGenBase.deepOcean || b == BiomeGenBase.frozenOcean) return true;
        if (BiomeDictionary.isBiomeOfType(b, BiomeDictionary.Type.OCEAN)) return true;
        return b.biomeName != null && b.biomeName.toLowerCase(Locale.ROOT)
            .contains("ocean");
    }

    private static boolean isDeepOcean(BiomeGenBase b) {
        if (!isOcean(b)) return false;
        if (b == BiomeGenBase.deepOcean || b.rootHeight <= -1.4F) return true;
        return b.biomeName != null && b.biomeName.toLowerCase(Locale.ROOT)
            .contains("deep");
    }

    private static boolean isOceanOrBeach(BiomeGenBase b) {
        if (b == null) return false;
        if (isOcean(b)) return true;
        return b == BiomeGenBase.beach || b == BiomeGenBase.coldBeach
            || b == BiomeGenBase.stoneBeach
            || BiomeDictionary.isBiomeOfType(b, BiomeDictionary.Type.BEACH);
    }

    private static int colorForBiome(RealisticBiomeBase rb, BiomeGenBase base, byte regionKind, int tempBand) {
        if (rb instanceof RealisticBiomeOcean || regionKind <= 1) {
            boolean deep = regionKind == 0
                || (rb instanceof RealisticBiomeOcean && ((RealisticBiomeOcean) rb).isDeepOcean());
            switch (tempBand) {
                case ClimateBands.BAND_FROZEN:
                    return deep ? 0xFF79B6D9 : 0xFFB5E6FA; // Ice-cyan / Frozen ocean
                case ClimateBands.BAND_COLD:
                    return deep ? 0xFF1A3A70 : 0xFF2C5DA6; // Deep indigo / Cold blue
                case ClimateBands.BAND_TEMPERATE:
                    return deep ? 0xFF184B8C : 0xFF2B74C8; // Classic ocean blue
                case ClimateBands.BAND_WARM:
                    return deep ? 0xFF1B6C8C : 0xFF2897BA; // Lukewarm teal
                default: // BAND_HOT -> Warm Ocean (coral reefs)
                    return 0xFF34CFC8; // Bright turquoise
            }
        }

        if (regionKind == 2) {
            if (tempBand == ClimateBands.BAND_FROZEN) return 0xFFD4EAF5; // Frozen beach
            if (base == BiomeGenBase.stoneBeach) return 0xFF8C9298; // Stony cliff coast
            return 0xFFE8DA96; // Sandy beach
        }

        if (base == null) return 0xFF60A040;
        String name = base.biomeName != null ? base.biomeName.toLowerCase(Locale.ROOT) : "";

        // Distinct highlights for key modded & special biomes
        if (name.contains("vampire")) return 0xFF7A389E; // Neorism Vampire Forest (purple)
        if (name.contains("magical") || name.contains("eldritch") || name.contains("taint")) return 0xFF9C5AC8;
        if (name.contains("mushroom")) return 0xFF9E6B88;

        // RWG & modded snowy/frozen biomes
        if (base.getEnableSnow() || BiomeDictionary.isBiomeOfType(base, BiomeDictionary.Type.SNOWY)) {
            if (rb == RealisticBiomeBase.polar || name.contains("desert")) return 0xFFF2F8FF;
            if (rb == RealisticBiomeBase.redwoodSnow) return 0xFFC5DCEB;
            return 0xFFE2EFF8;
        }

        // Jungles & lush wet biomes
        if (base == RWGBiomes.baseJungle || BiomeDictionary.isBiomeOfType(base, BiomeDictionary.Type.JUNGLE)) {
            return 0xFF1D7E36;
        }
        if (base == RWGBiomes.baseOasis || name.contains("oasis")) {
            return 0xFF4EC25E;
        }
        if (BiomeDictionary.isBiomeOfType(base, BiomeDictionary.Type.SWAMP)) {
            return 0xFF4B6E4A;
        }

        // Deserts, canyons, mesas
        if (rb == RealisticBiomeBase.mesa || rb == RealisticBiomeBase.mesaPlains
            || rb == RealisticBiomeBase.canyon
            || rb == RealisticBiomeBase.redDesertMountains
            || BiomeDictionary.isBiomeOfType(base, BiomeDictionary.Type.MESA)) {
            return 0xFFCC6A35; // Terracotta orange
        }
        if (base == RWGBiomes.baseHotDesert || BiomeDictionary.isBiomeOfType(base, BiomeDictionary.Type.SANDY)) {
            return 0xFFE6C265; // Desert sand
        }

        // Savannas & warm dry
        if (BiomeDictionary.isBiomeOfType(base, BiomeDictionary.Type.SAVANNA) || tempBand == ClimateBands.BAND_WARM) {
            return BiomeDictionary.isBiomeOfType(base, BiomeDictionary.Type.FOREST) ? 0xFF8AA83E : 0xFFB5AE47;
        }

        // Cold boreal taiga / redwoods / tundra
        if (tempBand == ClimateBands.BAND_COLD || BiomeDictionary.isBiomeOfType(base, BiomeDictionary.Type.COLD)) {
            if (name.contains("redwood")) return 0xFF3A6648;
            if (name.contains("plains") || name.contains("tundra")) return 0xFF6B8F65;
            return 0xFF497856;
        }

        // Temperate forests & plains
        if (BiomeDictionary.isBiomeOfType(base, BiomeDictionary.Type.FOREST)) {
            return 0xFF3E9C3C;
        }
        return 0xFF6BB846;
    }

    private static int colorForTemperature(float temp, byte regionKind) {
        // Smooth 5-band 26.4 climate gradient: blue -> cyan -> green -> yellow -> orange -> red.
        float t = Math.max(-0.85F, Math.min(0.85F, temp));
        int r;
        int g;
        int b;
        if (t < ClimateBands.TEMP_FROZEN_MAX) {
            // Frozen: deep ice-blue to bright cyan-white
            float k = Math.max(0.0F, Math.min(1.0F, (t + 0.85F) / 0.40F));
            r = lerp(40, 140, k);
            g = lerp(120, 225, k);
            b = 255;
        } else if (t < ClimateBands.TEMP_COLD_MAX) {
            // Cold: cyan-blue to cool teal-green
            float k = (t - ClimateBands.TEMP_FROZEN_MAX) / 0.30F;
            r = lerp(60, 75, k);
            g = lerp(180, 195, k);
            b = lerp(235, 130, k);
        } else if (t < ClimateBands.TEMP_TEMPERATE_MAX) {
            // Temperate: emerald green to warm lime
            float k = (t - ClimateBands.TEMP_COLD_MAX) / 0.35F;
            r = lerp(75, 165, k);
            g = lerp(195, 215, k);
            b = lerp(100, 65, k);
        } else if (t < ClimateBands.TEMP_WARM_MAX) {
            // Warm: yellow-gold to warm orange
            float k = (t - ClimateBands.TEMP_TEMPERATE_MAX) / 0.35F;
            r = lerp(220, 245, k);
            g = lerp(215, 145, k);
            b = lerp(60, 40, k);
        } else {
            // Hot: orange to deep red
            float k = Math.min(1.0F, (t - ClimateBands.TEMP_WARM_MAX) / 0.30F);
            r = 245;
            g = lerp(125, 45, k);
            b = lerp(35, 30, k);
        }
        // Darken oceans slightly so coastlines stay clearly legible in Temperature mode too.
        if (regionKind <= 1) {
            r = (int) (r * 0.72F);
            g = (int) (g * 0.72F);
            b = (int) (b * 0.78F);
        } else if (regionKind == 2) {
            r = (int) (r * 0.88F);
            g = (int) (g * 0.88F);
            b = (int) (b * 0.88F);
        }
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int lerp(int a, int b, float t) {
        return a + Math.round((b - a) * t);
    }

    private void uploadTextureIfDirty() {
        if (!textureDirty || mapTexture == null || currentResult == null) return;
        textureDirty = false;

        PreviewResult res = currentResult;
        int[] src = temperatureMode ? res.tempRgb : res.biomeRgb;
        int[] dst = mapTexture.getTextureData();
        System.arraycopy(src, 0, dst, 0, MAP_RES * MAP_RES);

        if (showStructures) {
            for (StructureMarker m : res.markers) {
                int px = (int) ((m.worldX - res.minX) / res.blocksPerPixel);
                int pz = (int) ((m.worldZ - res.minZ) / res.blocksPerPixel);
                int fill = m.type.color;
                int radius = m.type == StructureType.MONUMENT ? 2 : 1;
                for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                    int y = pz + dz;
                    if (y < 0 || y >= MAP_RES) continue;
                    for (int dx = -radius - 1; dx <= radius + 1; dx++) {
                        int x = px + dx;
                        if (x < 0 || x >= MAP_RES) continue;
                        int manhattan = Math.abs(dx) + Math.abs(dz);
                        if (m.type == StructureType.MONUMENT) {
                            if (manhattan <= 2) {
                                dst[y * MAP_RES + x] = fill;
                            } else if (manhattan == 3) {
                                dst[y * MAP_RES + x] = 0xFF101010;
                            }
                        } else {
                            if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                                dst[y * MAP_RES + x] = (dx == 0 && dz == 0) ? fill : 0xFF141414;
                            }
                        }
                    }
                }
                if (m.type != StructureType.MONUMENT && px >= 0 && px < MAP_RES && pz >= 0 && pz < MAP_RES) {
                    dst[pz * MAP_RES + px] = fill;
                }
            }
        }

        // Subtle center crosshair
        int mid = MAP_RES / 2;
        for (int d = -3; d <= 3; d++) {
            dst[mid * MAP_RES + (mid + d)] = 0xFFFFFFFF;
            dst[(mid + d) * MAP_RES + mid] = 0xFFFFFFFF;
        }

        // Player position marker (red with white border) when in-game
        if (inGame) {
            int ppx = (int) ((playerX - res.minX) / res.blocksPerPixel);
            int ppz = (int) ((playerZ - res.minZ) / res.blocksPerPixel);
            for (int dz = -2; dz <= 2; dz++) {
                int y = ppz + dz;
                if (y < 0 || y >= MAP_RES) continue;
                for (int dx = -2; dx <= 2; dx++) {
                    int x = ppx + dx;
                    if (x < 0 || x >= MAP_RES) continue;
                    boolean border = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                    dst[y * MAP_RES + x] = border ? 0xFFFFFFFF : 0xFFFF2222;
                }
            }
        }

        // Selected chunk target box (bright yellow-white hollow square) when in-game
        if (inGame && hasSelection) {
            int spx = (int) ((selectedX - res.minX) / res.blocksPerPixel);
            int spz = (int) ((selectedZ - res.minZ) / res.blocksPerPixel);
            for (int d = -4; d <= 4; d++) {
                setPixelSafe(dst, spx + d, spz - 4, 0xFFFFFF00);
                setPixelSafe(dst, spx + d, spz + 4, 0xFFFFFF00);
                setPixelSafe(dst, spx - 4, spz + d, 0xFFFFFF00);
                setPixelSafe(dst, spx + 4, spz + d, 0xFFFFFF00);
            }
        }

        mapTexture.updateDynamicTexture();
    }

    private static void setPixelSafe(int[] dst, int x, int y, int color) {
        if (x >= 0 && x < MAP_RES && y >= 0 && y < MAP_RES) {
            dst[y * MAP_RES + x] = color;
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        uploadTextureIfDirty();

        drawCenteredString(fontRendererObj, I18n.format("rwg.preview.title"), width / 2, 8, 0xFFFFFF);

        int left = 12;
        int yCursor = inGame ? 62 : 94;
        fontRendererObj.drawString(I18n.format("rwg.preview.seed"), left, 27, 0xCCCCCC);
        fontRendererObj.drawString(I18n.format("rwg.preview.size"), left, yCursor - 11, 0xCCCCCC);
        fontRendererObj.drawString(I18n.format("rwg.preview.center"), left, yCursor + 25, 0xCCCCCC);

        seedField.drawTextBox();
        sizeField.drawTextBox();
        centerXField.drawTextBox();
        centerZField.drawTextBox();

        // Compact structure color legend (and selected coords in-game) under buttons on left sidebar
        int legY = inGame ? yCursor + 184 : 234;
        if (inGame && hasSelection) {
            String sel = I18n.format("rwg.preview.selected", selectedX, selectedZ);
            fontRendererObj.drawString(sel, left, legY, 0xFFFF88);
            legY += 12;
        }
        if (legY + 50 < height - 34) {
            drawLegendEntry(left, legY, StructureType.MONUMENT);
            drawLegendEntry(left, legY + 11, StructureType.SHIPWRECK);
            drawLegendEntry(left, legY + 22, StructureType.OCEAN_RUINS);
            drawLegendEntry(left, legY + 33, StructureType.VILLAGE);
            drawLegendEntry(left, legY + 44, StructureType.SCATTERED);
        }

        // Map frame
        drawRect(mapX - 2, mapY - 2, mapX + mapDrawSize + 2, mapY + mapDrawSize + 2, 0xFF303030);
        drawRect(mapX - 1, mapY - 1, mapX + mapDrawSize + 1, mapY + mapDrawSize + 1, 0xFF000000);

        if (mapResource != null && currentResult != null) {
            mc.getTextureManager()
                .bindTexture(mapResource);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            drawTexturedQuad(mapX, mapY, mapDrawSize, mapDrawSize);
        }

        if (generating) {
            String msg = I18n.format("rwg.preview.generating", progressPercent);
            drawRect(
                mapX + 8,
                mapY + mapDrawSize / 2 - 10,
                mapX + mapDrawSize - 8,
                mapY + mapDrawSize / 2 + 10,
                0xB0000000);
            drawCenteredString(fontRendererObj, msg, mapX + mapDrawSize / 2, mapY + mapDrawSize / 2 - 4, 0xFFFFFF);
        }

        // Summary stats bar below the map
        PreviewResult res = currentResult;
        if (res != null) {
            int total = MAP_RES * MAP_RES;
            int pFrozen = res.bandCounts[0] * 100 / total;
            int pCold = res.bandCounts[1] * 100 / total;
            int pTemp = res.bandCounts[2] * 100 / total;
            int pWarm = res.bandCounts[3] * 100 / total;
            int pHot = res.bandCounts[4] * 100 / total;
            int pOcean = res.oceanPixels * 100 / total;
            String line1 = I18n.format("rwg.preview.stats.climate", pOcean, pFrozen, pCold, pTemp, pWarm, pHot);
            String line2 = I18n
                .format("rwg.preview.stats.structures", res.shipCount, res.ruinCount, res.monCount, res.villageCount);
            drawCenteredString(fontRendererObj, line1, mapX + mapDrawSize / 2, mapY + mapDrawSize + 6, 0xCCCCCC);
            drawCenteredString(fontRendererObj, line2, mapX + mapDrawSize / 2, mapY + mapDrawSize + 17, 0xAAAAAA);
        }

        super.drawScreen(mouseX, mouseY, partialTicks);

        // Hover tooltip over map pixels
        if (res != null && !contextMenu.isOpen()
            && mouseX >= mapX
            && mouseX < mapX + mapDrawSize
            && mouseY >= mapY
            && mouseY < mapY + mapDrawSize) {
            int px = Math.min(MAP_RES - 1, (int) ((long) (mouseX - mapX) * MAP_RES / mapDrawSize));
            int pz = Math.min(MAP_RES - 1, (int) ((long) (mouseY - mapY) * MAP_RES / mapDrawSize));
            int idx = pz * MAP_RES + px;

            int wx = res.minX + (int) ((px + 0.5D) * res.blocksPerPixel);
            int wz = res.minZ + (int) ((pz + 0.5D) * res.blocksPerPixel);
            int cx = wx >> 4;
            int cz = wz >> 4;

            BiomeGenBase b = res.biomes[idx];
            String biomeName = b != null && b.biomeName != null ? b.biomeName : "Unknown";
            String regionLabel = regionKindLabel(res.regionKinds[idx]);
            float temp = res.temps[idx];
            float hum = res.hums[idx];
            int band = ClimateBands.temperatureBand(temp);
            String bandLabel = I18n.format("rwg.preview.band." + band);

            List<String> lines = new ArrayList<>();
            lines.add(EnumChatFormatting.WHITE + biomeName + EnumChatFormatting.GRAY + " (" + regionLabel + ")");
            lines.add(
                EnumChatFormatting.AQUA + I18n.format(
                    "rwg.preview.tooltip.climate",
                    String.format(Locale.ROOT, "%+.2f", temp),
                    bandLabel,
                    String.format(Locale.ROOT, "%+.2f", hum)));
            lines.add(EnumChatFormatting.GRAY + I18n.format("rwg.preview.tooltip.coords", wx, wz, cx, cz));

            List<StructureMarker> nearby = findStructuresNearPixel(res, px, pz, cx, cz);
            if (!nearby.isEmpty()) {
                for (StructureMarker sm : nearby) {
                    lines.add(
                        EnumChatFormatting.GOLD + I18n.format(
                            "rwg.preview.tooltip.structure",
                            I18n.format(sm.type.langKey),
                            sm.chunkX,
                            sm.chunkZ));
                }
            }
            drawHoveringText(lines, mouseX, mouseY, fontRendererObj);
        }
        contextMenu.render(mouseX, mouseY);
    }

    private void drawLegendEntry(int x, int y, StructureType type) {
        drawRect(x, y + 1, x + 7, y + 8, 0xFF101010);
        drawRect(x + 1, y + 2, x + 6, y + 7, type.color);
        fontRendererObj.drawString(I18n.format(type.langKey), x + 10, y, 0xCCCCCC);
    }

    private static List<StructureMarker> findStructuresNearPixel(PreviewResult res, int px, int pz, int cx, int cz) {
        List<StructureMarker> found = new ArrayList<>();
        // Exact chunk hit first
        long cKey = (((long) cx) << 32) | (cz & 0xFFFFFFFFL);
        List<StructureMarker> exact = res.byChunk.get(cKey);
        if (exact != null) {
            found.addAll(exact);
        }
        // Also match any visible marker within 3 map pixels so clicking/hovering a marker dot always inspects it.
        for (StructureMarker m : res.markers) {
            if (found.contains(m)) continue;
            int mx = (int) ((m.worldX - res.minX) / res.blocksPerPixel);
            int mz = (int) ((m.worldZ - res.minZ) / res.blocksPerPixel);
            if (Math.abs(mx - px) <= 3 && Math.abs(mz - pz) <= 3) {
                found.add(m);
            }
        }
        return found;
    }

    private static String regionKindLabel(byte kind) {
        switch (kind) {
            case 0:
                return I18n.format("rwg.preview.region.deep_ocean");
            case 1:
                return I18n.format("rwg.preview.region.ocean");
            case 2:
                return I18n.format("rwg.preview.region.coast");
            default:
                return I18n.format("rwg.preview.region.land");
        }
    }

    private static void drawTexturedQuad(int x, int y, int w, int h) {
        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        tess.addVertexWithUV(x, y + h, 0.0D, 0.0D, 1.0D);
        tess.addVertexWithUV(x + w, y + h, 0.0D, 1.0D, 1.0D);
        tess.addVertexWithUV(x + w, y, 0.0D, 1.0D, 0.0D);
        tess.addVertexWithUV(x, y, 0.0D, 0.0D, 0.0D);
        tess.draw();
    }

    private enum StructureType {

        MONUMENT("rwg.preview.struct.monument", 0xFF00FFD0),
        SHIPWRECK("rwg.preview.struct.shipwreck", 0xFFD98B38),
        OCEAN_RUINS("rwg.preview.struct.ruins", 0xFF5CE6FF),
        VILLAGE("rwg.preview.struct.village", 0xFFFFE53B),
        SCATTERED("rwg.preview.struct.scattered", 0xFFE65CE6);

        final String langKey;
        final int color;

        StructureType(String langKey, int color) {
            this.langKey = langKey;
            this.color = color;
        }
    }

    private static final class StructureMarker {

        final StructureType type;
        final int chunkX;
        final int chunkZ;
        final int worldX;
        final int worldZ;

        StructureMarker(StructureType type, int chunkX, int chunkZ, int worldX, int worldZ) {
            this.type = type;
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.worldX = worldX;
            this.worldZ = worldZ;
        }
    }

    private static final class PreviewResult {

        final long seed;
        final int minX;
        final int minZ;
        final int size;
        final double blocksPerPixel;
        final int[] biomeRgb;
        final int[] tempRgb;
        final BiomeGenBase[] biomes;
        final float[] temps;
        final float[] hums;
        final byte[] regionKinds;
        final int[] bandCounts;
        final int oceanPixels;
        final List<StructureMarker> markers;
        final Map<Long, List<StructureMarker>> byChunk;
        final int shipCount;
        final int ruinCount;
        final int monCount;
        final int villageCount;
        final int scatterCount;

        PreviewResult(long seed, int minX, int minZ, int size, double blocksPerPixel, int[] biomeRgb, int[] tempRgb,
            BiomeGenBase[] biomes, float[] temps, float[] hums, byte[] regionKinds, int[] bandCounts, int oceanPixels,
            List<StructureMarker> markers, Map<Long, List<StructureMarker>> byChunk, int shipCount, int ruinCount,
            int monCount, int villageCount, int scatterCount) {
            this.seed = seed;
            this.minX = minX;
            this.minZ = minZ;
            this.size = size;
            this.blocksPerPixel = blocksPerPixel;
            this.biomeRgb = biomeRgb;
            this.tempRgb = tempRgb;
            this.biomes = biomes;
            this.temps = temps;
            this.hums = hums;
            this.regionKinds = regionKinds;
            this.bandCounts = bandCounts;
            this.oceanPixels = oceanPixels;
            this.markers = markers;
            this.byChunk = byChunk;
            this.shipCount = shipCount;
            this.ruinCount = ruinCount;
            this.monCount = monCount;
            this.villageCount = villageCount;
            this.scatterCount = scatterCount;
        }
    }
}
