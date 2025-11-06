package org.justice2x.herobrine.migration;

import java.util.List;
import java.util.Optional;

public record MigrationResult(
        boolean success,
        String message,
        FogProfile profile,
        List<String> warnings
) {
    public static MigrationResult failure(String message, List<String> warnings) {
        return new MigrationResult(false, message, null, List.copyOf(warnings));
    }

    public static MigrationResult success(String message, FogProfile profile, List<String> warnings) {
        return new MigrationResult(true, message, profile, List.copyOf(warnings));
    }

    public Optional<FogProfile> profileOptional() {
        return Optional.ofNullable(profile);
    }
}
