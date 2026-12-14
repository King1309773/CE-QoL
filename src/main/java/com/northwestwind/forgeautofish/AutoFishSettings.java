package com.northwestwind.forgeautofish;

/** Client preferences; deliberately independent of Forge config and Minecraft initialization. */
public final class AutoFishSettings {
    public static final int MAX_CONFIRMED_REELS = 999;
    public static boolean showStatus=true,protectRod=true;
    public static int durabilityReserve=10,hudX=8,hudBottom=58;
    public static int confirmedReelLimit;
    public static double hudScale = 1.0;
    private AutoFishSettings() { }
}
