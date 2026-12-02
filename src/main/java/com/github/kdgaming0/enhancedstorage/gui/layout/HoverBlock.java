package com.github.kdgaming0.enhancedstorage.gui.layout;

/**
 * Screen area covered by something drawn later (the page shown in the middle of the screen), where the parts drawn
 * underneath must not show hover feedback or tooltips.
 */
@FunctionalInterface
public interface HoverBlock {

    HoverBlock NONE = (x, y) -> false;

    boolean blocks(int x, int y);
}
