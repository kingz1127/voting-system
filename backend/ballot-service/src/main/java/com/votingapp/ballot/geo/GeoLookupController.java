package com.votingapp.ballot.geo;

import com.votingapp.ballot.geo.core.GeoText;
import com.votingapp.ballot.geo.dto.LgaListResponse;
import com.votingapp.common.enums.NigerianState;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;

/** Public (registration happens before login). Reference data only. */
@RestController
@RequestMapping(path = "/geo", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Geo reference", description = "LGA names for registration pickers")
public class GeoLookupController {

    private final GeoRuntime runtime;

    public GeoLookupController(GeoRuntime runtime) {
        this.runtime = runtime;
    }

    @GetMapping("/lgas")
    @Operation(
            summary = "LGA names of a state, exactly as used by the location check",
            description = "state = NigerianState enum name, e.g. LAGOS or FCT_ABUJA. "
                    + "source=none means no LGA boundary file is installed; the client should fall back to free text."
    )
    public ResponseEntity<LgaListResponse> lgas(@RequestParam("state") String state) {
        NigerianState s = GeoText.stateFromEnumName(state)
                .orElseThrow(() -> new IllegalArgumentException("Unknown state: " + state));
        List<String> names = runtime.boundaries().lgaNames(s);
        LgaListResponse body = new LgaListResponse(s.name(), names.isEmpty() ? "none" : "boundaries", names);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofHours(12)).cachePublic())
                .body(body);
    }
}
