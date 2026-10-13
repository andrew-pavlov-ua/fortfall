package io.github.andrew_pavlov_ua.fortfall.heart;

import github.nighter.smartspawner.api.SmartSpawnerProvider;
import github.nighter.smartspawner.api.data.SpawnerDataDTO;
import io.github.andrew_pavlov_ua.fortfall.heart.HeartStore.Heart;
import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.GriefPrevention;

/** Heart spawner boost through SmartSpawner's API. Separate class so it only loads when SmartSpawner is installed. */
final class HeartSpawners {

    private HeartSpawners() {}

    /** Sets each spawner's delay: base delay, minus the claim owner's Heart bonus. Spawners outside Heart claims get the base. */
    static void apply(FortressHearts hearts, long baseDelayTicks) {
        var api = SmartSpawnerProvider.getAPI();
        if (api == null) {
            return;
        }
        HeartRules rules = hearts.rules();
        for (SpawnerDataDTO spawner : api.getAllSpawners()) {
            Claim claim = GriefPrevention.instance.dataStore.getClaimAt(spawner.getLocation(), false, null);
            Heart heart = claim == null || claim.getOwnerID() == null ? null : hearts.store().of(claim.getOwnerID());
            double faster = heart == null ? 0 : rules.spawnerSpeedPerLevel() * hearts.effectiveLevel(heart) / 100.0;
            long wanted = Math.max(20, Math.round(baseDelayTicks * (1 - faster)));
            if (spawner.getBaseSpawnerDelay() != wanted) {
                api.getSpawnerModifier(spawner.getSpawnerId()).setBaseSpawnerDelay(wanted).applyChanges();
            }
        }
    }
}
