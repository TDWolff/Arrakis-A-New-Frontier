package io.github.tdwolff.arrakis.character;

/** Who a character stands with. It can change during the game. */
public enum Allegiance implements Choice {
    UNALIGNED("unaligned", "~"),
    ATREIDES("atreides", "~"),
    HARKONNEN("harkonnen", "~"),
    FREMEN("fremen", "~"),
    SMUGGLERS("smugglers", "~");

    private final String id;
    private final String perks;

    Allegiance(String id, String perks) {
        this.id = id;
        this.perks = perks;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    @Override
    public String group() {
        return "allegiance";
    }

    @Override
    public String perks() {
        return perks;
    }
}
