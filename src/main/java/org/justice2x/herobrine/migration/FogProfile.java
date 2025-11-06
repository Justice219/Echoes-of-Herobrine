package org.justice2x.herobrine.migration;

import org.justice2x.herobrine.encounter.EncounterPersona;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Normalized representation of legacy *From the Fog* settings that Echoes can consume.
 */
public final class FogProfile {

    private final double suspicionMultiplier;
    private final Map<EncounterPersona, Double> personaWeights;

    public FogProfile(double suspicionMultiplier, Map<EncounterPersona, Double> personaWeights) {
        this.suspicionMultiplier = suspicionMultiplier;
        EnumMap<EncounterPersona, Double> copy = new EnumMap<>(EncounterPersona.class);
        copy.putAll(personaWeights);
        this.personaWeights = Collections.unmodifiableMap(copy);
    }

    public double suspicionMultiplier() {
        return suspicionMultiplier;
    }

    public Map<EncounterPersona, Double> personaWeights() {
        return personaWeights;
    }

    public double personaWeight(EncounterPersona persona) {
        return personaWeights.getOrDefault(persona, 1.0);
    }
}
