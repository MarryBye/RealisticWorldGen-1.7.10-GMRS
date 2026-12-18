package com.marrybye.rwg.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiCreateWorld;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.GuiScreenEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import rwg.RWG;

/**
 * Hooks {@link GuiCreateWorld} so RWG is always selected as the sole world type (vanilla types hidden and switching
 * locked), the customize button displays "Preview", and seed text stays synced with the WCC-hosted preview screen.
 */
public final class RwgCreateWorldHook {

    private static final int WORLD_TYPE_BUTTON_ID = 5;
    private static final int CUSTOMIZE_BUTTON_ID = 8;

    private static Field selectedIndexField;
    private static Field seedField;
    private static Field seedStringField;
    private static Method updateDisplayStringsMethod;
    private static boolean fieldsResolved;

    private GuiCreateWorld trackedGui;
    private GuiButton trackedWorldTypeButton;
    private GuiButton trackedCustomizeButton;

    private static void ensureFields() {
        if (fieldsResolved) return;
        fieldsResolved = true;
        selectedIndexField = findField(GuiCreateWorld.class, "field_146331_K", "selectedIndex");
        seedField = findField(GuiCreateWorld.class, "field_146335_h", "textboxSeed");
        seedStringField = findField(GuiCreateWorld.class, "field_146329_I", "seed");
        updateDisplayStringsMethod = findMethod(GuiCreateWorld.class, "func_146319_h", "updateDisplayStrings");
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

    private static Method findMethod(Class<?> cls, String... names) {
        for (String name : names) {
            try {
                Method m = cls.getDeclaredMethod(name);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) {}
        }
        return null;
    }

    private static void forceRwgSelected(GuiCreateWorld gui) {
        if (gui == null) return;
        ensureFields();
        if (selectedIndexField == null) return;
        try {
            int rwgId = RWG.worldtype.getWorldTypeID();
            if (selectedIndexField.getInt(gui) != rwgId) {
                selectedIndexField.setInt(gui, rwgId);
                if (updateDisplayStringsMethod != null) {
                    updateDisplayStringsMethod.invoke(gui);
                }
            }
        } catch (Throwable ignored) {}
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
            trackedWorldTypeButton = null;
            trackedCustomizeButton = null;
            return;
        }
        trackedGui = (GuiCreateWorld) event.gui;
        trackedWorldTypeButton = null;
        trackedCustomizeButton = null;
        if (event.buttonList != null) {
            for (Object obj : event.buttonList) {
                if (obj instanceof GuiButton) {
                    GuiButton btn = (GuiButton) obj;
                    if (btn.id == WORLD_TYPE_BUTTON_ID) {
                        trackedWorldTypeButton = btn;
                    } else if (btn.id == CUSTOMIZE_BUTTON_ID) {
                        trackedCustomizeButton = btn;
                    }
                }
            }
        }
        forceRwgSelected(trackedGui);
        if (trackedWorldTypeButton != null) {
            trackedWorldTypeButton.enabled = false;
        }
        if (trackedCustomizeButton != null) {
            trackedCustomizeButton.displayString = I18n.format("rwg.preview.button");
        }
    }

    @SubscribeEvent
    public void onActionPerformed(GuiScreenEvent.ActionPerformedEvent.Pre event) {
        if (event.gui instanceof GuiCreateWorld && event.button != null && event.button.id == WORLD_TYPE_BUTTON_ID) {
            event.setCanceled(true);
            forceRwgSelected((GuiCreateWorld) event.gui);
        }
    }

    @SubscribeEvent
    public void onDrawScreen(GuiScreenEvent.DrawScreenEvent.Pre event) {
        if (!(event.gui instanceof GuiCreateWorld) || event.gui != trackedGui) {
            return;
        }
        forceRwgSelected(trackedGui);
        if (trackedWorldTypeButton != null) {
            trackedWorldTypeButton.enabled = false;
        }
        if (trackedCustomizeButton != null) {
            trackedCustomizeButton.displayString = I18n.format("rwg.preview.button");
        }
    }
}
