package io.github.tdwolff.arrakis.wreck;

import net.minecraft.util.StringRepresentable;

/** The sizes of crashed ship. Each has one design for now. */
public enum WreckTier implements StringRepresentable {
    /** An ornithopter that went in nose first. */
    SMALL("small", 26, 9, 3, 6, 4, 3, 5),
    /** A wide, flat cargo flyer lying on one edge. */
    MEDIUM("medium", 22, 14, 4, 14, 8, 10, 14),
    /** A vast hull that broke in two, far out in the deep desert. It has rooms inside. */
    LARGE("large", 50, 42, 6, 54, 12, 30, 40);

    public static final StringRepresentable.EnumCodec<WreckTier> CODEC = StringRepresentable.fromEnum(WreckTier::values);

    private final String name;
    /** No part of the wreck, debris included, lies further from its middle than this. */
    public final int reach;
    /** The same for the body alone, without wings and debris. */
    final int body;
    /** How much the ground may rise and fall under the body. */
    final int unevenness;
    /** How far any rock must be from the end of its reach. */
    final int clearance;
    /** How many chunks any other wreck must keep away from this one, from hull to hull. */
    public final int space;
    final int leastScrap;
    final int mostScrap;

    WreckTier(String name, int reach, int body, int unevenness, int clearance, int space, int leastScrap, int mostScrap) {
        this.name = name;
        this.reach = reach;
        this.body = body;
        this.unevenness = unevenness;
        this.clearance = clearance;
        this.space = space;
        this.leastScrap = leastScrap;
        this.mostScrap = mostScrap;
    }

    /** The least distance between the middles of two wrecks, in blocks. Whichever wants more room gets it. */
    public int apart(WreckTier other) {
        return Math.max(space, other.space) * 16 + reach + other.reach;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
