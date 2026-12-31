package io.github.tdwolff.arrakis.wreck;

import net.minecraft.util.StringRepresentable;

/** The sizes of crashed ship. Each has one design for now. */
public enum WreckTier implements StringRepresentable {
    /** An escape pod. */
    SMALL("small", 10, 3, 8, 3, 5, 1, 1),
    /** A cargo lighter. */
    MEDIUM("medium", 24, 4, 14, 10, 14, 3, 4),
    /** A hauler with a broken back, far out in the deep desert. */
    LARGE("large", 48, 6, 56, 30, 40, 9, 12);

    public static final StringRepresentable.EnumCodec<WreckTier> CODEC = StringRepresentable.fromEnum(WreckTier::values);

    private final String name;
    /** No part of the wreck, debris included, lies further from its middle than this. */
    public final int reach;
    /** How much the ground may rise and fall underneath. */
    final int unevenness;
    /** How far any rock must be from the end of its reach. */
    final int clearance;
    final int leastScrap;
    final int mostScrap;
    final int leastLockers;
    final int mostLockers;

    WreckTier(String name, int reach, int unevenness, int clearance, int leastScrap, int mostScrap, int leastLockers, int mostLockers) {
        this.name = name;
        this.reach = reach;
        this.unevenness = unevenness;
        this.clearance = clearance;
        this.leastScrap = leastScrap;
        this.mostScrap = mostScrap;
        this.leastLockers = leastLockers;
        this.mostLockers = mostLockers;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
