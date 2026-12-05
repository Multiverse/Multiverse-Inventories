package org.mvplugins.multiverse.inventories.destination;

import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.ApiStatus;
import org.mvplugins.multiverse.core.destination.DestinationInstance;
import org.mvplugins.multiverse.core.world.MultiverseWorld;
import org.mvplugins.multiverse.core.world.WorldManager;
import org.mvplugins.multiverse.external.jetbrains.annotations.NotNull;
import org.mvplugins.multiverse.external.vavr.control.Option;
import org.mvplugins.multiverse.inventories.MultiverseInventories;
import org.mvplugins.multiverse.inventories.handleshare.SingleShareReader;
import org.mvplugins.multiverse.inventories.profile.key.ProfileTypes;
import org.mvplugins.multiverse.inventories.share.Sharables;
import org.mvplugins.multiverse.inventories.util.FutureNow;

@ApiStatus.AvailableSince("5.4")
public final class InventoriesRespawnDestinationInstance extends DestinationInstance<InventoriesRespawnDestinationInstance, InventoriesRespawnDestination> {

    private final MultiverseInventories inventories;
    private final WorldManager worldManager;
    private final String worldName;

    public InventoriesRespawnDestinationInstance(InventoriesRespawnDestination destination, MultiverseInventories inventories, WorldManager worldManager, String worldName) {
        super(destination);
        this.inventories = inventories;
        this.worldManager = worldManager;
        this.worldName = worldName;
    }

    @Override
    public @NotNull Option<Location> getLocation(@NotNull Entity teleportee) {
        if (!(teleportee instanceof Player player)) {
            return worldManager.getLoadedWorld(worldName).map(MultiverseWorld::getSpawnLocation);
        }
        //todo: Possibly check that bed/anchor has not been destroyed, and if so, fall back to world spawn.
        //todo: Support async fetching of destination location
        return Option.of(FutureNow.get(SingleShareReader
                .of(inventories, player, worldName, ProfileTypes.forPlayer(player), Sharables.BED_SPAWN)
                .read()))
                .orElse(() -> worldManager.getLoadedWorld(worldName).map(MultiverseWorld::getSpawnLocation));
    }

    @Override
    public @NotNull Option<Vector> getVelocity(@NotNull Entity teleportee) {
        return Option.none();
    }

    @Override
    public boolean checkTeleportSafety() {
        return true;
    }

    @Override
    public @NotNull Option<String> getFinerPermissionSuffix() {
        return Option.of(worldName);
    }

    @Override
    protected @NotNull String serialise() {
        return worldName;
    }
}
