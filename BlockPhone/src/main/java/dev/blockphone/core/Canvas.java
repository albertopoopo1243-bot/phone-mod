package dev.blockphone.core;

import java.util.UUID;

/** Drawing surface for the phone screen: 112 x 240 units, y down. */
public interface Canvas {
    void rect(float x, float y, float w, float h, int argb);

    void text(String text, float x, float y, int argb, float scale);

    /** Width in units at scale 1. */
    int textWidth(String text);

    /** Draws the (u,v,uw,vh) region of a player's 64x64 skin. */
    void skin(UUID player, int u, int v, int uw, int vh, float x, float y, float w, float h);
}
