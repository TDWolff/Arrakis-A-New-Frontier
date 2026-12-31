package io.github.tdwolff.arrakis.character;

/** How a character looks. It can change at any time. */
public enum Look implements Choice {
    NEWCOMER("newcomer", "+"),
    SPICE_TOUCHED("spice_touched", "+");

    private final String id;
    private final String perks;

    Look(String id, String perks) {
        this.id = id;
        this.perks = perks;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    @Override
    public String group() {
        return "look";
    }

    @Override
    public String perks() {
        return perks;
    }
}
