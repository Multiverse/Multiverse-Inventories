package org.mvplugins.multiverse.inventories.destination;

import java.util.Collection;

import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.ApiStatus;
import org.jvnet.hk2.annotations.Service;
import org.mvplugins.multiverse.core.destination.Destination;
import org.mvplugins.multiverse.core.destination.DestinationSuggestionPacket;
import org.mvplugins.multiverse.core.locale.MVCorei18n;
import org.mvplugins.multiverse.core.utils.result.Attempt;
import org.mvplugins.multiverse.core.utils.result.FailureReason;
import org.mvplugins.multiverse.core.world.WorldManager;
import org.mvplugins.multiverse.external.acf.locales.MessageKey;
import org.mvplugins.multiverse.external.acf.locales.MessageKeyProvider;
import org.mvplugins.multiverse.external.jakarta.inject.Inject;
import org.mvplugins.multiverse.external.jetbrains.annotations.NotNull;
import org.mvplugins.multiverse.external.jetbrains.annotations.Nullable;
import org.mvplugins.multiverse.inventories.MultiverseInventories;

@ApiStatus.AvailableSince("5.4")
@Service
public final class InventoriesRespawnDestination implements Destination<InventoriesRespawnDestination, InventoriesRespawnDestinationInstance, InventoriesRespawnDestination.InstanceFailureReason> {

    private final MultiverseInventories inventories;
    private final WorldManager worldManager;

    @Inject
    public InventoriesRespawnDestination(MultiverseInventories inventories, WorldManager worldManager) {
        this.inventories = inventories;
        this.worldManager = worldManager;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "ir";
    }

    @Override
    public Attempt<InventoriesRespawnDestinationInstance, InventoriesRespawnDestination.InstanceFailureReason> getDestinationInstance(@NotNull CommandSender sender, @NotNull String destinationParams) {
        if (!worldManager.isLoadedWorld(destinationParams)) {
            return Attempt.failure(InstanceFailureReason.WORLD_NOT_FOUND);
        }
        return Attempt.success(new InventoriesRespawnDestinationInstance(
                this,
                inventories,
                worldManager,
                destinationParams));
    }

    @Override
    public @NotNull Collection<DestinationSuggestionPacket> suggestDestinations(@NotNull CommandSender commandSender, @Nullable String destinationParams) {
        return worldManager.getLoadedWorlds().stream()
                .map(world -> new DestinationSuggestionPacket(this, world.getName(), world.getName()))
                .toList();
    }

    public enum InstanceFailureReason implements FailureReason {
        WORLD_NOT_FOUND(MVCorei18n.DESTINATION_SHARED_FAILUREREASON_WORLDNOTFOUND)
        ;

        private final MessageKeyProvider messageKey;

        InstanceFailureReason(MessageKeyProvider message) {
            this.messageKey = message;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public MessageKey getMessageKey() {
            return messageKey.getMessageKey();
        }
    }
}
