package pos.api.dto;

import java.util.List;

public record UpdateManifestResponse(List<ArtifactInfo> artifacts) {

    public record ArtifactInfo(
            String name,
            String version,
            String sha256,
            String downloadUrl
    ) {
    }
}
