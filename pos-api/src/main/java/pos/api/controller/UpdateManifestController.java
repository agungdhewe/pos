package pos.api.controller;

import pos.api.dto.UpdateManifestResponse;
import pos.api.service.UpdateManifestService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/updates")
public class UpdateManifestController {

    private final UpdateManifestService updateManifestService;

    public UpdateManifestController(UpdateManifestService updateManifestService) {
        this.updateManifestService = updateManifestService;
    }

    @GetMapping("/manifest")
    public UpdateManifestResponse getManifest() {
        return updateManifestService.getManifest();
    }
}
