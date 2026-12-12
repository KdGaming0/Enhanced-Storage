package com.github.kdgaming0.enhancedstorage.config;

import com.github.kdgaming0.enhancedstorage.EnhancedStorage;
import com.github.kdgaming0.enhancedstorage.gui.PageOpenSound;
import eu.midnightdust.lib.config.ButtonEntry;
import eu.midnightdust.lib.config.MidnightConfigScreen;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.components.EditBox;

/**
 * Colors the Custom Sound text field red while it doesn't name a known sound. MidnightLib can only check text length,
 * so the field is found in the open config screen's list and recolored before each frame.
 */
public final class CustomSoundField {

    private static final String FIELD = "customOpenSound";
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int ERROR_COLOR = 0xFFFF7777;

    private CustomSoundField() {
    }

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof MidnightConfigScreen configScreen) || !EnhancedStorage.MOD_ID.equals(configScreen.modid)) return;
            EditBox[] cachedBox = new EditBox[1];
            String[] lastValue = new String[1];
            //? if <26.4 {
            ScreenEvents.beforeExtract(screen).register((s, graphics, mouseX, mouseY, delta) ->
                    recolor(configScreen, cachedBox, lastValue));
            //?} else {
            /*ScreenEvents.beforeExtract(screen).register((s, graphics) ->
                    recolor(configScreen, cachedBox, lastValue));
            *///?}
        });
    }

    private static void recolor(MidnightConfigScreen screen, EditBox[] cachedBox, String[] lastValue) {
        EditBox box = cachedBox[0];
        if (box == null) {
            if (screen.list == null) return;
            for (ButtonEntry entry : screen.list.children()) {
                if (entry.info == null || !FIELD.equals(entry.info.fieldName)) continue;
                for (var widget : entry.buttons) {
                    if (widget instanceof EditBox found) {
                        box = found;
                        cachedBox[0] = found;
                        break;
                    }
                }
                break;
            }
            if (box == null) return;
        }
        String value = box.getValue();
        if (value.equals(lastValue[0])) return;
        lastValue[0] = value;
        box.setTextColor(PageOpenSound.isSoundName(value) ? TEXT_COLOR : ERROR_COLOR);
    }
}
