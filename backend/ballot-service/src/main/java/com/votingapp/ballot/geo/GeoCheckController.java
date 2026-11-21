package com.votingapp.ballot.geo;

import com.votingapp.ballot.geo.dto.GeoCheckRequest;
import com.votingapp.ballot.geo.dto.GeoCheckResponse;
import com.votingapp.ballot.geo.dto.GeoPolicyResponse;
import com.votingapp.ballot.security.AuthenticationPrincipal;
import com.votingapp.ballot.security.RequestContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/votes", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Location check", description = "Prove you are inside your registered area before voting")
public class GeoCheckController {

    private final GeoVerificationService service;
    private final GeoProperties props;

    public GeoCheckController(GeoVerificationService service, GeoProperties props) {
        this.service = service;
        this.props = props;
    }

    @GetMapping("/geo-policy")
    @Operation(summary = "Is the location check enforced?")
    public GeoPolicyResponse policy() {
        return new GeoPolicyResponse(props.enforcement(), (int) props.passTtl().toSeconds(), (int) props.maxAccuracyMeters());
    }

    @PostMapping(path = "/geo-check", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Check the voter's location and issue a short-lived location pass",
            description = """
                    Always answers 200. When allowed=true the response carries a `geoPass`
                    that must be sent as the `X-Geo-Pass` header on POST /votes.
                    When allowed=false, `code` says why and `retryable` says whether trying
                    again can help (weak GPS signal) or not (VPN, wrong area).
                    Coordinates are used for this decision only and are never stored.
                    """
    )
    public GeoCheckResponse check(@Valid @RequestBody GeoCheckRequest request, HttpServletRequest http) {
        AuthenticationPrincipal caller = RequestContext.requirePrincipal();
        return service.check(caller.userId(), request, http.getHeader("X-Forwarded-For"), http.getRemoteAddr());
    }
}
