package com.votingapp.ballot.geo.core;

import com.votingapp.common.enums.NigerianState;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** Name matching between boundary files, registrations and the NigerianState enum. */
public final class GeoText {

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern LGA_WORDS =
            Pattern.compile("\\blocal government area\\b|\\blocal government\\b|\\blga\\b");
    private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]+");

    /** Boundary datasets spell some states differently from the enum. */
    private static final Map<String, NigerianState> ALIASES = Map.of(
            "federalcapitalterritory", NigerianState.FCT_ABUJA,
            "federalcapitalterritoryabuja", NigerianState.FCT_ABUJA,
            "fct", NigerianState.FCT_ABUJA,
            "abuja", NigerianState.FCT_ABUJA,
            "nassarawa", NigerianState.NASARAWA
    );

    private GeoText() {
    }

    /** "Ikeja LGA", "IKEJA", "Ikéja" and " ikeja " all become "ikeja". */
    public static String normalize(String s) {
        if (s == null) {
            return "";
        }
        String n = Normalizer.normalize(s, Normalizer.Form.NFD);
        n = MARKS.matcher(n).replaceAll("").toLowerCase(Locale.ROOT);
        n = LGA_WORDS.matcher(n).replaceAll("");
        return NON_ALNUM.matcher(n).replaceAll("");
    }

    public static Optional<NigerianState> stateFromName(String name) {
        String key = normalize(name);
        if (key.isEmpty()) {
            return Optional.empty();
        }
        NigerianState alias = ALIASES.get(key);
        if (alias != null) {
            return Optional.of(alias);
        }
        for (NigerianState s : NigerianState.values()) {
            if (normalize(s.name().replace('_', ' ')).equals(key)) {
                return Optional.of(s);
            }
        }
        return Optional.empty();
    }

    /** The voter's registeredState arrives as the enum name (e.g. "AKWA_IBOM"). */
    public static Optional<NigerianState> stateFromEnumName(String enumName) {
        if (enumName == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(NigerianState.valueOf(enumName.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
