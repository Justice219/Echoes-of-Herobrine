package org.justice2x.herobrine.config;

import org.justice2x.herobrine.Herobrine;
import org.justice2x.herobrine.encounter.EncounterDirector;

import java.util.function.Consumer;

public final class ConfigService {

    private final EncounterDirector director;
    private EchoesConfig config;

    public ConfigService(EncounterDirector director) {
        this.director = director;
        this.config = EchoesConfig.load();
        this.config.syncWithDirector(director);
    }

    public EchoesConfig config() {
        return config;
    }

    public void reload() {
        this.config = EchoesConfig.load();
        this.config.syncWithDirector(director);
    }

    public void update(Consumer<EchoesConfig> mutator) {
        mutator.accept(config);
        config.save();
    }

    public boolean isModuleEnabled(String id) {
        return config.isModuleEnabled(id);
    }

    public boolean shrineEnabled() {
        return config.shrineEnabled();
    }

    public void onDefinitionsReloaded() {
        config.syncWithDirector(director);
        config.save();
    }
}
