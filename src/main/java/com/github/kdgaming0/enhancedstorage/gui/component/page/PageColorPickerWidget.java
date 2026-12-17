package com.github.kdgaming0.enhancedstorage.gui.component.page;

import com.daqem.uilib.api.widget.IWidget;
import com.github.kdgaming0.enhancedstorage.storage.data.BackpackColor;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.OptionalInt;
import java.util.function.IntConsumer;

/**
 * Interactive page color picker with a 2D saturation/brightness square, hue bar, 16 dye preset swatches,
 * and a {@code #RRGGBB} hex input box.
 */
public class PageColorPickerWidget extends AbstractWidget implements IWidget {

    public static final int PREFERRED_WIDTH = 128;
    public static final int PREFERRED_HEIGHT = 132;

    private static final int SV_HEIGHT = 76;
    private static final int HUE_WIDTH = 14;
    private static final int SECTION_GAP = 6;
    private static final int SV_HUE_GAP = 4;
    private static final int SV_STEP = 2;

    private static final int SWATCH_COLS = 8;
    private static final int SWATCH_ROWS = 2;
    private static final int SWATCH_WIDTH = 14;
    private static final int SWATCH_HEIGHT = 12;
    private static final int SWATCH_GAP = 2;

    private static final int HEX_ROW_HEIGHT = 18;
    private static final int PREVIEW_SIZE = 18;
    private static final int PREVIEW_GAP = 4;

    private static final int BORDER_COLOR = 0xFF000000;
    private static final int MARKER_LIGHT = 0xFFFFFFFF;
    private static final int MARKER_DARK = 0xFF000000;
    private static final int[] HUE_STOPS = {
            0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000
    };

    private final IntConsumer onChange;
    private final EditBox hexBox;
    private float hue;
    private float saturation;
    private float value;
    private int currentRgb;
    private boolean updatingHex;
    private DragTarget dragTarget = DragTarget.NONE;
    private float cachedGradientHue = Float.NaN;
    private int @Nullable [] svTopColors;

    public PageColorPickerWidget(int x, int y, int width, int height, Font font, int initialRgb, IntConsumer onChange) {
        super(x, y, width, height, Component.literal("Page Color"));
        this.onChange = onChange;

        int hexY = y + hexRowOffsetY();
        int hexX = x + PREVIEW_SIZE + PREVIEW_GAP;
        int hexW = Math.max(40, width - PREVIEW_SIZE - PREVIEW_GAP);
        this.hexBox = new EditBox(font, hexX, hexY, hexW, HEX_ROW_HEIGHT, Component.literal("Hex color"));
        this.hexBox.setMaxLength(7);
        this.hexBox.setResponder(this::onHexChanged);

        setRgbInternal(initialRgb, true);
    }

    public static int hsvToRgb(float h, float s, float v) {
        float hueWrapped = ((h % 360.0F) + 360.0F) % 360.0F;
        float sat = Math.clamp(s, 0.0F, 1.0F);
        float val = Math.clamp(v, 0.0F, 1.0F);

        float c = val * sat;
        float x = c * (1.0F - Math.abs((hueWrapped / 60.0F) % 2.0F - 1.0F));
        float m = val - c;
        float r, g, b;
        if (hueWrapped < 60.0F) {
            r = c; g = x; b = 0;
        } else if (hueWrapped < 120.0F) {
            r = x; g = c; b = 0;
        } else if (hueWrapped < 180.0F) {
            r = 0; g = c; b = x;
        } else if (hueWrapped < 240.0F) {
            r = 0; g = x; b = c;
        } else if (hueWrapped < 300.0F) {
            r = x; g = 0; b = c;
        } else {
            r = c; g = 0; b = x;
        }
        int ri = Math.clamp(Math.round((r + m) * 255.0F), 0, 255);
        int gi = Math.clamp(Math.round((g + m) * 255.0F), 0, 255);
        int bi = Math.clamp(Math.round((b + m) * 255.0F), 0, 255);
        return (ri << 16) | (gi << 8) | bi;
    }

    public static float[] rgbToHsv(int rgb) {
        float r = ((rgb >> 16) & 0xFF) / 255.0F;
        float g = ((rgb >> 8) & 0xFF) / 255.0F;
        float b = (rgb & 0xFF) / 255.0F;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float delta = max - min;

        float h;
        if (delta == 0.0F) {
            h = 0.0F;
        } else if (max == r) {
            h = 60.0F * (((g - b) / delta) % 6.0F);
        } else if (max == g) {
            h = 60.0F * (((b - r) / delta) + 2.0F);
        } else {
            h = 60.0F * (((r - g) / delta) + 4.0F);
        }
        if (h < 0.0F) h += 360.0F;
        float s = max == 0.0F ? 0.0F : delta / max;
        return new float[]{h, s, max};
    }

    public static OptionalInt parseHexRgb(String text) {
        if (text == null) return OptionalInt.empty();
        String s = text.trim();
        if (s.startsWith("#")) s = s.substring(1);
        if (s.length() != 6) return OptionalInt.empty();
        try {
            return OptionalInt.of(Integer.parseInt(s, 16) & 0xFFFFFF);
        } catch (NumberFormatException e) {
            return OptionalInt.empty();
        }
    }

    private int svWidth() {
        return getWidth() - HUE_WIDTH - SV_HUE_GAP;
    }

    private int hueX() {
        return getX() + svWidth() + SV_HUE_GAP;
    }

    private int swatchesOffsetY() {
        return SV_HEIGHT + SECTION_GAP;
    }

    private int hexRowOffsetY() {
        return swatchesOffsetY() + SWATCH_ROWS * SWATCH_HEIGHT + (SWATCH_ROWS - 1) * SWATCH_GAP + SECTION_GAP;
    }

    private void setRgbInternal(int rgb, boolean syncHex) {
        this.currentRgb = rgb & 0xFFFFFF;
        float[] hsv = rgbToHsv(this.currentRgb);
        // Preserve hue when the color is desaturated (gray/white/black) so dragging doesn't jump.
        if (hsv[1] > 0.001F) this.hue = hsv[0];
        this.saturation = hsv[1];
        this.value = hsv[2];
        if (syncHex) syncHexBox();
    }

    private void syncHexBox() {
        updatingHex = true;
        hexBox.setValue(String.format(Locale.ROOT, "#%06X", currentRgb));
        updatingHex = false;
    }

    private void onHexChanged(String text) {
        if (updatingHex) return;
        OptionalInt parsed = parseHexRgb(text);
        if (parsed.isPresent()) {
            setRgbInternal(parsed.getAsInt(), false);
            onChange.accept(currentRgb);
        }
    }

    private void applySvAt(double mx, double my) {
        int innerW = Math.max(1, svWidth() - 2);
        int innerH = Math.max(1, SV_HEIGHT - 2);
        this.saturation = Math.clamp((float) (mx - (getX() + 1)) / Math.max(1, innerW - 1), 0.0F, 1.0F);
        this.value = Math.clamp(1.0F - (float) (my - (getY() + 1)) / Math.max(1, innerH - 1), 0.0F, 1.0F);
        commitFromHsv();
    }

    private void applyHueAt(double my) {
        int innerH = Math.max(1, SV_HEIGHT - 2);
        this.hue = Math.clamp((float) (my - (getY() + 1)) / Math.max(1, innerH - 1), 0.0F, 1.0F) * 359.9F;
        commitFromHsv();
    }

    private void commitFromHsv() {
        this.currentRgb = hsvToRgb(hue, saturation, value);
        syncHexBox();
        onChange.accept(currentRgb);
    }

    private boolean isOverSv(double mx, double my) {
        return mx >= getX() && mx < getX() + svWidth() && my >= getY() && my < getY() + SV_HEIGHT;
    }

    private boolean isOverHue(double mx, double my) {
        int hx = hueX();
        return mx >= hx && mx < hx + HUE_WIDTH && my >= getY() && my < getY() + SV_HEIGHT;
    }

    private int swatchAt(double mx, double my) {
        int top = getY() + swatchesOffsetY();
        BackpackColor[] presets = BackpackColor.values();
        for (int i = 0; i < presets.length; i++) {
            int col = i % SWATCH_COLS;
            int row = i / SWATCH_COLS;
            int sx = getX() + col * (SWATCH_WIDTH + SWATCH_GAP);
            int sy = top + row * (SWATCH_HEIGHT + SWATCH_GAP);
            if (mx >= sx && mx < sx + SWATCH_WIDTH && my >= sy && my < sy + SWATCH_HEIGHT) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(@NonNull MouseButtonEvent event, boolean doubleClick) {
        if (!this.active || !this.visible) return false;
        double mx = event.x();
        double my = event.y();

        if (hexBox.mouseClicked(event, doubleClick)) {
            hexBox.setFocused(true);
            dragTarget = DragTarget.NONE;
            return true;
        }
        hexBox.setFocused(false);

        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;

        if (isOverSv(mx, my)) {
            dragTarget = DragTarget.SV;
            applySvAt(mx, my);
            return true;
        }
        if (isOverHue(mx, my)) {
            dragTarget = DragTarget.HUE;
            applyHueAt(my);
            return true;
        }
        int swatch = swatchAt(mx, my);
        if (swatch >= 0) {
            dragTarget = DragTarget.NONE;
            setRgbInternal(BackpackColor.values()[swatch].rgb(), true);
            onChange.accept(currentRgb);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(@NonNull MouseButtonEvent event, double dragX, double dragY) {
        if (dragTarget == DragTarget.SV) {
            applySvAt(event.x(), event.y());
            return true;
        }
        if (dragTarget == DragTarget.HUE) {
            applyHueAt(event.y());
            return true;
        }
        if (hexBox.isFocused()) {
            return hexBox.mouseDragged(event, dragX, dragY);
        }
        return false;
    }

    @Override
    public boolean mouseReleased(@NonNull MouseButtonEvent event) {
        if (dragTarget != DragTarget.NONE) {
            dragTarget = DragTarget.NONE;
            return true;
        }
        return hexBox.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(@NonNull KeyEvent event) {
        if (hexBox.isFocused()) {
            return hexBox.keyPressed(event);
        }
        return false;
    }

    @Override
    public boolean charTyped(@NonNull CharacterEvent event) {
        if (hexBox.isFocused()) {
            return hexBox.charTyped(event);
        }
        return false;
    }

    public boolean isHexFocused() {
        return hexBox.isFocused();
    }

    public void releaseFocus() {
        hexBox.setFocused(false);
    }

    //~ if >=26.4 'graphics, int mouseX, int mouseY, float partialTick)' -> 'graphics)' {
    @Override
    protected void extractWidgetRenderState(@NonNull GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
    //~}
        int x = getX();
        int y = getY();
        int sw = svWidth();

        // 1. 2D Saturation / Brightness square (1px border kept inside widget bounds)
        int svInnerW = Math.max(1, sw - 2);
        int svInnerH = Math.max(1, SV_HEIGHT - 2);
        graphics.fill(x, y, x + sw, y + SV_HEIGHT, BORDER_COLOR);
        int[] topColors = svTopColors(svInnerW);
        for (int col = 0, idx = 0; col < svInnerW; col += SV_STEP, idx++) {
            int colW = Math.min(SV_STEP, svInnerW - col);
            graphics.fillGradient(x + 1 + col, y + 1, x + 1 + col + colW, y + 1 + svInnerH, topColors[idx], 0xFF000000);
        }
        int markerX = Math.clamp(x + 1 + Math.round(saturation * (svInnerW - 1)), x + 2, x + sw - 3);
        int markerY = Math.clamp(y + 1 + Math.round((1.0F - value) * (svInnerH - 1)), y + 2, y + SV_HEIGHT - 3);
        drawOutline(graphics, markerX - 2, markerY - 2, 5, 5, MARKER_DARK);
        drawOutline(graphics, markerX - 1, markerY - 1, 3, 3, MARKER_LIGHT);

        // 2. Vertical Hue bar (1px border kept inside widget bounds)
        int hx = hueX();
        graphics.fill(hx, y, hx + HUE_WIDTH, y + SV_HEIGHT, BORDER_COLOR);
        int segments = HUE_STOPS.length - 1;
        for (int i = 0; i < segments; i++) {
            int segTop = y + 1 + (i * svInnerH) / segments;
            int segBottom = y + 1 + ((i + 1) * svInnerH) / segments;
            graphics.fillGradient(hx + 1, segTop, hx + HUE_WIDTH - 1, segBottom, HUE_STOPS[i], HUE_STOPS[i + 1]);
        }
        int hueY = Math.clamp(y + 1 + Math.round((hue / 360.0F) * (svInnerH - 1)), y + 1, y + SV_HEIGHT - 2);
        graphics.fill(hx, hueY - 1, hx + HUE_WIDTH, hueY + 2, MARKER_DARK);
        graphics.fill(hx + 1, hueY, hx + HUE_WIDTH - 1, hueY + 1, MARKER_LIGHT);

        // 3. 16 preset dye swatches
        int swatchTop = y + swatchesOffsetY();
        BackpackColor[] presets = BackpackColor.values();
        for (int i = 0; i < presets.length; i++) {
            int col = i % SWATCH_COLS;
            int row = i / SWATCH_COLS;
            int sx = x + col * (SWATCH_WIDTH + SWATCH_GAP);
            int sy = swatchTop + row * (SWATCH_HEIGHT + SWATCH_GAP);
            int rgb = presets[i].rgb();
            graphics.fill(sx, sy, sx + SWATCH_WIDTH, sy + SWATCH_HEIGHT, BORDER_COLOR);
            graphics.fill(sx + 1, sy + 1, sx + SWATCH_WIDTH - 1, sy + SWATCH_HEIGHT - 1, ARGB.opaque(rgb));
            if (rgb == currentRgb) {
                drawOutline(graphics, sx, sy, SWATCH_WIDTH, SWATCH_HEIGHT, MARKER_LIGHT);
            }
        }

        // 4. Preview swatch + hex EditBox
        int hexY = y + hexRowOffsetY();
        graphics.fill(x, hexY, x + PREVIEW_SIZE, hexY + PREVIEW_SIZE, BORDER_COLOR);
        graphics.fill(x + 1, hexY + 1, x + PREVIEW_SIZE - 1, hexY + PREVIEW_SIZE - 1, ARGB.opaque(currentRgb));

        //~ if >=26.4 'graphics, mouseX, mouseY, partialTick)' -> 'graphics)'
        hexBox.extractRenderState(graphics, mouseX, mouseY, partialTick);

        //? if <26.4 {
        int mx = mouseX;
        int my = mouseY;
        //?} else {
        /*int mx = graphics.mouseX();
        int my = graphics.mouseY();
        *///?}
        if (isOverSv(mx, my) || isOverHue(mx, my)) {
            graphics.requestCursor(CursorTypes.CROSSHAIR);
        } else if (swatchAt(mx, my) >= 0) {
            graphics.requestCursor(CursorTypes.POINTING_HAND);
        } else if (hexBox.isMouseOver(mx, my)) {
            graphics.requestCursor(CursorTypes.IBEAM);
        }
    }

    private int[] svTopColors(int sw) {
        int count = (sw + SV_STEP - 1) / SV_STEP;
        int[] colors = svTopColors;
        if (colors != null && colors.length == count && cachedGradientHue == hue) {
            return colors;
        }
        if (colors == null || colors.length != count) {
            colors = new int[count];
            svTopColors = colors;
        }
        for (int col = 0, idx = 0; col < sw; col += SV_STEP, idx++) {
            float sat = (float) col / Math.max(1, sw - 1);
            colors[idx] = ARGB.opaque(hsvToRgb(hue, sat, 1.0F));
        }
        cachedGradientHue = hue;
        return colors;
    }

    private static void drawOutline(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y, x + 1, y + h, color);
        graphics.fill(x + w - 1, y, x + w, y + h, color);
    }

    @Override
    protected void updateWidgetNarration(@NonNull NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }

    private enum DragTarget {
        NONE, SV, HUE
    }
}
