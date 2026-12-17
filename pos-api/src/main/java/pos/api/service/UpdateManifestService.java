package pos.api.service;

import pos.api.dto.UpdateManifestResponse;
import pos.api.dto.UpdateManifestResponse.ArtifactInfo;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class UpdateManifestService {

    public UpdateManifestResponse getManifest() {
        return new UpdateManifestResponse(List.of(
                new ArtifactInfo("pos.jar", "0.1.0", "", "/downloads/pos-0.1.0.jar"),
                new ArtifactInfo("printer.jar", "0.1.0", "", "/downloads/printer-0.1.0.jar"),
                new ArtifactInfo("edc.jar", "0.1.0", "", "/downloads/edc-0.1.0.jar"),
                new ArtifactInfo("pos-api.jar", "0.1.0", "", "/downloads/pos-api-0.1.0.jar"),
                new ArtifactInfo("promo.jar", "0.1.0", "", "/downloads/promo-0.1.0.jar")
        ));
    }
}
