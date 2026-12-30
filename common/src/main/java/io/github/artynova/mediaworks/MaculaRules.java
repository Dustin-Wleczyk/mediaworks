package io.github.artynova.mediaworks;

import at.petrak.hexcasting.api.misc.MediaConstants;

final class MaculaRules {
    static final long ACTION_COST = MediaConstants.DUST_UNIT / 100;

    private MaculaRules() {}

    static int roundedCoordinate(double value) {
        return (int) Math.clamp(Math.round(value), Integer.MIN_VALUE, Integer.MAX_VALUE);
    }

    static long expiration(long now, double duration) {
        return duration < 0 ? -1 : now + (long) duration;
    }
}
