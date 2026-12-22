package dev.rlcraftceaddons.ceqol.client.tools;

/** Track the real player only. Existing hurt animation at activation is not a new hit. */
final class CameraGuard {
    private float health, absorption;
    private int hurt;

    enum Reason { DAMAGE, ABSORPTION }

    static boolean low(float health, float max, ToolSettings options) {
        return options.blockLowHealth && health * 100.0 <= max * (double)options.healthThreshold;
    }

    void record(float hp, float shield, int timer) {
        health = hp;
        absorption = shield;
        hurt = timer;
    }

    Reason check(float hp, float shield, int timer, ToolSettings options) {
        // A fully absorbed hit can also start the hurt animation. Let the shield switch own it.
        boolean lostShield = shield < absorption;
        boolean hurtBody = hp < health || (!lostShield && timer > hurt);
        record(hp, shield, timer);
        if (hurtBody && options.returnOnDamage) return Reason.DAMAGE;
        if (lostShield && options.returnOnAbsorption) return Reason.ABSORPTION;
        return null;
    }
}
