package com.marrybye.rwg.client;

import java.lang.reflect.Field;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiCreateWorld;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.GuiScreenEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import rwg.RWG;

/**
 * Hooks {@link GuiCreateWorld} so the WorldType customize button displays "Preview" when RWG is selected, and provides
 * reflective seed syncing between {@link GuiCreateWorld} and {@link GuiRwgPreview}.
 */
public final class RwgCreateWorldHook {

    private static final int CUSTOMIZE_BUTTON_ID = 8;

    private static Field selectedIndexField;
    private static Field seedField;
    private static Field seedStringField;
    private static boolean fieldsResolved;

    private GuiCreateWorld trackedGui;
    private GuiButton trackedCustomizeButton;
    private String originalCustomizeText;

    private static void ensureFields() {
        if (fieldsResolved) return;
        fieldsResolved = true;
        selectedIndexField = findField(GuiCreateWorld.class, "field_146331_K", "selectedIndex");
        seedField = findField(GuiCreateWorld.class, "field_146335_h", "textboxSeed");
        seedStringField = findField(GuiCreateWorld.class, "field_146329_I", "seed");
    }

    private static Field findField(Class<?> cls, String... names) {
        for (String name : names) {
            try {
                Field f = cls.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {}
        }
        return null;
    }

    public static boolean isRwgSelected(GuiCreateWorld gui) {
        if (gui == null) return false;
        ensureFields();
        if (selectedIndexField == null) return false;
        try {
            int idx = selectedIndexField.getInt(gui);
            return idx >= 0 && idx < WorldType.worldTypes.length && WorldType.worldTypes[idx] == RWG.worldtype;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static String readSeedText(GuiCreateWorld gui) {
        if (gui == null) return "";
        ensureFields();
        try {
            if (seedField != null) {
                Object obj = seedField.get(gui);
                if (obj instanceof GuiTextField) {
                    String text = ((GuiTextField) obj).getText();
                    if (text != null && !text.isEmpty()) return text;
                }
            }
            if (seedStringField != null) {
                Object obj = seedStringField.get(gui);
                if (obj instanceof String) {
                    return (String) obj;
                }
            }
        } catch (Throwable ignored) {}
        return "";
    }

    public static void writeSeedText(GuiCreateWorld gui, String text) {
        if (gui == null || text == null) return;
        ensureFields();
        try {
            if (seedField != null) {
                Object obj = seedField.get(gui);
                if (obj instanceof GuiTextField) {
                    ((GuiTextField) obj).setText(text);
                }
            }
            if (seedStringField != null) {
                seedStringField.set(gui, text);
            }
        } catch (Throwable ignored) {}
    }

    @SubscribeEvent
    public void onInitGui(GuiScreenEvent.InitGuiEvent.Post event) {
        if (!(event.gui instanceof GuiCreateWorld)) {
            trackedGui = null;
            trackedCustomizeButton = null;
            originalCustomizeText = null;
            return;
        }
        trackedGui = (GuiCreateWorld) event.gui;
        trackedCustomizeButton = null;
        originalCustomizeText = null;
        if (event.buttonList == null) return;
        for (Object obj : event.buttonList) {
            if (obj instanceof GuiButton) {
                GuiButton btn = (GuiButton) obj;
                if (btn.id == CUSTOMIZE_BUTTON_ID) {
                    trackedCustomizeButton = btn;
                    originalCustomizeText = btn.displayString;
                    break;
                }
            }
        }
    }

    @SubscribeEvent
    public void onDrawScreen(GuiScreenEvent.DrawScreenEvent.Pre event) {
        if (!(event.gui instanceof GuiCreateWorld) || event.gui != trackedGui || trackedCustomizeButton == null) {
            return;
        }
        if (isRwgSelected(trackedGui)) {
            trackedCustomizeButton.displayString = I18n.format("rwg.preview.button");
        } else if (originalCustomizeText != null) {
            trackedCustomizeButton.displayString = originalCustomizeText;
        }
    }
}
