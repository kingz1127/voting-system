package com.votingapp.ballot.geo.core;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * A tiny made-up Nigeria: country = lng 0..10 / lat 0..10.
 * Lagos = (2..4, 2..4) with LGAs Ikeja (2..3, 2..3) and Surulere (3..4, 2..3).
 * Kano  = (6..8, 6..8) with LGAs Kano Municipal (6..7, 6..7) and Fagge (7..8, 6..7).
 * FCT   = (5..6, 5..6) with no LGA data (exercises the state-level fallback).
 */
final class GeoFixtures {

    private GeoFixtures() {
    }

    private static String square(double x1, double y1, double x2, double y2) {
        return "{\"type\":\"Polygon\",\"coordinates\":[[[" + x1 + "," + y1 + "],[" + x2 + "," + y1 + "],["
                + x2 + "," + y2 + "],[" + x1 + "," + y2 + "],[" + x1 + "," + y1 + "]]]}";
    }

    private static String feature(String name, String geometry) {
        return "{\"type\":\"Feature\",\"properties\":{\"shapeName\":\"" + name + "\"},\"geometry\":" + geometry + "}";
    }

    private static java.io.InputStream stream(String... features) {
        String json = "{\"type\":\"FeatureCollection\",\"features\":[" + String.join(",", features) + "]}";
        return new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
    }

    static BoundaryIndex index() throws IOException {
        return BoundaryIndex.load(
                stream(feature("Nigeria", square(0, 0, 10, 10))),
                stream(
                        feature("Lagos", square(2, 2, 4, 4)),
                        feature("Kano", square(6, 6, 8, 8)),
                        feature("Federal Capital Territory", square(5, 5, 6, 6))),
                stream(
                        feature("Ikeja", square(2, 2, 3, 3)),
                        feature("Surulere", square(3, 2, 4, 3)),
                        feature("Kano Municipal", square(6, 6, 7, 7)),
                        feature("Fagge", square(7, 6, 8, 7))));
    }

    static BoundaryIndex countryOnly() throws IOException {
        return BoundaryIndex.load(stream(feature("Nigeria", square(0, 0, 10, 10))), null, null);
    }
}
