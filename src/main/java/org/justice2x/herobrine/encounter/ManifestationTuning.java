package org.justice2x.herobrine.encounter;

import net.minecraft.util.Identifier;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Data container describing manifestation tuning knobs loaded from datapacks (see PRD §Manifestations & Content).
 */
public record ManifestationTuning(
        double suspicionDelta,
        double minSuspicion,
        int durationTicks,
        boolean sharedVision,
        Set<String> tags,
        Set<EncounterPersona> personaTags,
        List<Identifier> audioCues
) {

    public ManifestationTuning {
        tags = Set.copyOf(tags);
        personaTags = personaTags.isEmpty() ? EnumSet.noneOf(EncounterPersona.class) : EnumSet.copyOf(personaTags);
        audioCues = List.copyOf(audioCues);
    }

    public static ManifestationTuning defaultTuning() {
        return new ManifestationTuning(
                5.0,
                0.0,
                200,
                true,
                Collections.emptySet(),
                EnumSet.noneOf(EncounterPersona.class),
                List.of()
        );
    }
}
