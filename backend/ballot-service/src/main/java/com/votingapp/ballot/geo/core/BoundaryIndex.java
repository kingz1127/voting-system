package com.votingapp.ballot.geo.core;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.common.enums.NigerianState;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.geom.prep.PreparedGeometry;
import org.locationtech.jts.geom.prep.PreparedGeometryFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Nigeria's country outline, its 37 state areas and its LGAs, with point-in-area
 * tests. Built from GeoJSON (country / ADM1 / ADM2 files). Every dataset is
 * optional except what the caller needs: missing states or LGAs simply mean the
 * check falls back to a coarser level.
 *
 * LGA files carry no state attribute, so each LGA is assigned to the state that
 * contains its interior point. LGAs are then looked up by (state, normalised name).
 */
public final class BoundaryIndex {

    /** One named area with a prepared geometry for fast containment tests. */
    public record Area(String name, Geometry geometry, PreparedGeometry prepared) {
        static Area of(String name, Geometry g) {
            return new Area(name, g, PreparedGeometryFactory.prepare(g));
        }
    }

    private static final double METERS_PER_DEGREE = 111_320.0;
    private static final String[] NAME_KEYS = {
            "shapeName", "name", "NAME", "NAME_2", "NAME_1", "ADM2_EN", "ADM1_EN",
            "admin2Name", "admin1Name", "lganame", "LGAName", "statename", "StateName"
    };

    private static final GeometryFactory GF = new GeometryFactory();
    private static final ObjectMapper JSON = new ObjectMapper();

    private final Area country;
    private final Map<NigerianState, Area> states;
    private final Map<NigerianState, Map<String, Area>> lgas;
    private final List<String> warnings;

    private BoundaryIndex(Area country, Map<NigerianState, Area> states,
                          Map<NigerianState, Map<String, Area>> lgas, List<String> warnings) {
        this.country = country;
        this.states = states;
        this.lgas = lgas;
        this.warnings = warnings;
    }

    /** Any stream may be null (dataset not installed). */
    public static BoundaryIndex load(InputStream countryGeoJson, InputStream statesGeoJson, InputStream lgasGeoJson)
            throws IOException {
        List<String> warnings = new ArrayList<>();

        Area country = null;
        if (countryGeoJson != null) {
            Geometry union = null;
            for (Feature f : readFeatures(countryGeoJson)) {
                union = union == null ? f.geometry() : union.union(f.geometry());
            }
            if (union != null) {
                country = Area.of("Nigeria", union);
            }
        }

        Map<NigerianState, Area> states = new EnumMap<>(NigerianState.class);
        if (statesGeoJson != null) {
            for (Feature f : readFeatures(statesGeoJson)) {
                Optional<NigerianState> key = GeoText.stateFromName(f.name());
                if (key.isEmpty()) {
                    warnings.add("State name not recognised, skipped: '" + f.name() + "'");
                    continue;
                }
                Area existing = states.get(key.get());
                Geometry g = existing == null ? f.geometry() : existing.geometry().union(f.geometry());
                states.put(key.get(), Area.of(key.get().name(), g));
            }
            if (states.size() != NigerianState.values().length) {
                warnings.add("Loaded " + states.size() + " of " + NigerianState.values().length + " states");
            }
        }

        Map<NigerianState, Map<String, Area>> lgas = new EnumMap<>(NigerianState.class);
        if (lgasGeoJson != null) {
            if (states.isEmpty()) {
                warnings.add("LGA file given without a state file: LGAs cannot be assigned to states and are ignored");
            } else {
                int unassigned = 0;
                for (Feature f : readFeatures(lgasGeoJson)) {
                    Optional<NigerianState> owner = ownerState(f.geometry(), states);
                    if (owner.isEmpty()) {
                        unassigned++;
                        continue;
                    }
                    String key = GeoText.normalize(f.name());
                    if (key.isEmpty()) {
                        continue;
                    }
                    Map<String, Area> byName = lgas.computeIfAbsent(owner.get(), s -> new HashMap<>());
                    Area existing = byName.get(key);
                    Geometry g = existing == null ? f.geometry() : existing.geometry().union(f.geometry());
                    String display = existing != null ? existing.name() : f.name().trim();
                    byName.put(key, Area.of(display, g));
                }
                if (unassigned > 0) {
                    warnings.add(unassigned + " LGA(s) could not be assigned to a state and were skipped");
                }
            }
        }
        return new BoundaryIndex(country, states, lgas, warnings);
    }

    private static Optional<NigerianState> ownerState(Geometry lga, Map<NigerianState, Area> states) {
        Point p = lga.getInteriorPoint();
        for (Map.Entry<NigerianState, Area> e : states.entrySet()) {
            if (e.getValue().prepared().covers(p)) {
                return Optional.of(e.getKey());
            }
        }
        // Simplified datasets can leave a sliver between polygons: take the nearest state within ~2 km.
        NigerianState nearest = null;
        double best = 2_000.0 / METERS_PER_DEGREE;
        for (Map.Entry<NigerianState, Area> e : states.entrySet()) {
            double d = e.getValue().geometry().distance(p);
            if (d < best) {
                best = d;
                nearest = e.getKey();
            }
        }
        return Optional.ofNullable(nearest);
    }

    // ------------------------------------------------------------------ queries

    public boolean hasCountry() {
        return country != null;
    }

    public boolean hasStates() {
        return !states.isEmpty();
    }

    public boolean hasLgas() {
        return !lgas.isEmpty();
    }

    public int stateCount() {
        return states.size();
    }

    public int lgaCount() {
        int n = 0;
        for (Map<String, Area> m : lgas.values()) {
            n += m.size();
        }
        return n;
    }

    public List<String> warnings() {
        return warnings;
    }

    public boolean insideCountry(double lat, double lng, double bufferMeters) {
        return country != null && within(country, lat, lng, bufferMeters);
    }

    public Optional<Area> state(NigerianState s) {
        return Optional.ofNullable(states.get(s));
    }

    /** Looks an LGA up by its normalised name inside the given state. */
    public Optional<Area> lga(NigerianState s, String lgaName) {
        Map<String, Area> byName = lgas.get(s);
        if (byName == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(byName.get(GeoText.normalize(lgaName)));
    }

    /** LGA display names of a state, A to Z (feeds the registration picker). */
    public List<String> lgaNames(NigerianState s) {
        Map<String, Area> byName = lgas.get(s);
        if (byName == null) {
            return List.of();
        }
        List<String> names = new ArrayList<>();
        for (Area a : byName.values()) {
            names.add(a.name());
        }
        names.sort(Comparator.comparing(String::toLowerCase));
        return names;
    }

    /** True if the point is inside the area, or within bufferMeters of its edge. */
    public static boolean within(Area area, double lat, double lng, double bufferMeters) {
        Point p = GF.createPoint(new Coordinate(lng, lat));
        if (area.prepared().covers(p)) {
            return true;
        }
        return bufferMeters > 0 && area.geometry().isWithinDistance(p, bufferMeters / METERS_PER_DEGREE);
    }

    // ------------------------------------------------------------------ GeoJSON

    private record Feature(String name, Geometry geometry) {
    }

    private static List<Feature> readFeatures(InputStream in) throws IOException {
        JsonNode root = JSON.readTree(in);
        List<Feature> out = new ArrayList<>();
        JsonNode features = "FeatureCollection".equals(root.path("type").asText()) ? root.path("features") : null;
        if (features == null || !features.isArray()) {
            throw new IOException("Expected a GeoJSON FeatureCollection");
        }
        for (JsonNode f : features) {
            Geometry g = toGeometry(f.path("geometry"));
            if (g == null || g.isEmpty()) {
                continue;
            }
            if (!g.isValid()) {
                g = g.buffer(0); // repairs self-touching rings in simplified datasets
            }
            out.add(new Feature(featureName(f.path("properties")), g));
        }
        return out;
    }

    private static String featureName(JsonNode props) {
        for (String k : NAME_KEYS) {
            String v = props.path(k).asText("").trim();
            if (!v.isEmpty()) {
                return v;
            }
        }
        return "";
    }

    private static Geometry toGeometry(JsonNode g) {
        String type = g.path("type").asText("");
        JsonNode c = g.path("coordinates");
        if ("Polygon".equals(type)) {
            return polygon(c);
        }
        if ("MultiPolygon".equals(type)) {
            List<Polygon> polys = new ArrayList<>();
            for (JsonNode p : c) {
                Polygon poly = polygon(p);
                if (poly != null) {
                    polys.add(poly);
                }
            }
            return polys.isEmpty() ? null : GF.createMultiPolygon(polys.toArray(new Polygon[0]));
        }
        return null;
    }

    private static Polygon polygon(JsonNode rings) {
        if (!rings.isArray() || rings.isEmpty()) {
            return null;
        }
        LinearRing shell = ring(rings.get(0));
        if (shell == null) {
            return null;
        }
        List<LinearRing> holes = new ArrayList<>();
        for (int i = 1; i < rings.size(); i++) {
            LinearRing h = ring(rings.get(i));
            if (h != null) {
                holes.add(h);
            }
        }
        return GF.createPolygon(shell, holes.toArray(new LinearRing[0]));
    }

    private static LinearRing ring(JsonNode pts) {
        if (!pts.isArray() || pts.size() < 3) {
            return null;
        }
        List<Coordinate> cs = new ArrayList<>();
        for (JsonNode p : pts) {
            cs.add(new Coordinate(p.get(0).asDouble(), p.get(1).asDouble())); // GeoJSON order is [lng, lat]
        }
        if (!cs.get(0).equals2D(cs.get(cs.size() - 1))) {
            cs.add(new Coordinate(cs.get(0)));
        }
        return cs.size() < 4 ? null : GF.createLinearRing(cs.toArray(new Coordinate[0]));
    }
}
