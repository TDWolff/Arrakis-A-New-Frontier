package io.github.tdwolff.arrakis.character;

/** Where a character grew up. Permanent. */
public enum Homeworld implements Choice {
    ARRAKIS("arrakis", "+-"),
    CALADAN("caladan", "+-"),
    GIEDI_PRIME("giedi_prime", "+-"),
    TRADER("trader", "+~");

    private final String id;
    private final String perks;

    Homeworld(String id, String perks) {
        this.id = id;
        this.perks = perks;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    @Override
    public String group() {
        return "homeworld";
    }

    @Override
    public String perks() {
        return perks;
    }
}
