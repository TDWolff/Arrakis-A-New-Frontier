package io.github.tdwolff.arrakis.character;

import java.util.List;
import java.util.function.Consumer;

/** Where recalled places go. Only a player's own game sets it, so that servers never touch anything that draws. */
public final class MentalMapSink {
    private static Consumer<List<MentalPlace>> sink = places -> {};

    private MentalMapSink() {}

    public static void set(Consumer<List<MentalPlace>> sink) {
        MentalMapSink.sink = sink;
    }

    public static void accept(List<MentalPlace> places) {
        sink.accept(places);
    }
}
