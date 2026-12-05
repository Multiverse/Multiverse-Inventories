package org.mvplugins.multiverse.inventories

import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.entity.Entity
import org.bukkit.entity.EntityType
import org.mockbukkit.mockbukkit.entity.PlayerMock
import org.mvplugins.multiverse.core.destination.DestinationInstance
import org.mvplugins.multiverse.core.destination.DestinationsProvider
import org.mvplugins.multiverse.core.world.WorldManager
import org.mvplugins.multiverse.core.world.options.CreateWorldOptions
import org.mvplugins.multiverse.inventories.config.InventoriesConfig
import org.mvplugins.multiverse.inventories.profile.container.ProfileContainerStoreProvider
import org.mvplugins.multiverse.inventories.profile.key.ContainerType
import org.mvplugins.multiverse.inventories.profile.key.ContainerType.GROUP
import org.mvplugins.multiverse.inventories.profile.key.ContainerType.WORLD
import org.mvplugins.multiverse.inventories.share.Sharable
import org.mvplugins.multiverse.inventories.share.Sharables
import org.mvplugins.multiverse.inventories.share.Sharables.BED_SPAWN
import org.mvplugins.multiverse.inventories.share.Sharables.LAST_LOCATION
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DestinationTest : TestWithMockBukkit() {

    private lateinit var destinationsProvider: DestinationsProvider
    private lateinit var profileStores: ProfileContainerStoreProvider
    private lateinit var inventoriesConfig: InventoriesConfig
    private lateinit var player: PlayerMock

    @BeforeTest
    fun setUp() {
        destinationsProvider = service(DestinationsProvider::class.java)
        profileStores = service(ProfileContainerStoreProvider::class.java)
        inventoriesConfig = service(InventoriesConfig::class.java)

        // Saved so reloadConfig() keeps it; groups only share last_location while the optional share is active
        inventoriesConfig.activeOptionalShares = Sharables.fromSharables(LAST_LOCATION)
        inventoriesConfig.save()
        writeResourceToConfigFile("/destination/destination_groups.yml", "groups.yml")
        multiverseInventories.reloadConfig()

        val worldManager = service(WorldManager::class.java)
        listOf("world1", "world2", "ll_shared1", "ll_shared2", "ll_disabled", "bed_shared").forEach {
            assertTrue(worldManager.createWorld(CreateWorldOptions.worldName(it)).isSuccess)
        }

        player = server.addPlayer("Benji_0224")
        assertTrue(player.teleport(spawn("world1")))
    }

    @Test
    fun `Destinations fail to parse for unknown world`() {
        assertTrue(destinationsProvider.parseDestination("ll:unknown").isFailure)
        assertTrue(destinationsProvider.parseDestination("ir:unknown").isFailure)
    }

    @Test
    fun `Destinations serialise and expose world as permission suffix`() {
        listOf("ll", "ir").forEach { id ->
            val destination = parse("$id:world2")
            assertEquals("$id:world2", destination.toString())
            assertEquals("world2", destination.finerPermissionSuffix.orNull)
            assertTrue(destination.getVelocity(player).isEmpty)
        }
        assertFalse(parse("ll:world2").checkTeleportSafety())
        assertTrue(parse("ir:world2").checkTeleportSafety())
    }

    @Test
    fun `Destinations suggest all loaded worlds`() {
        val expected = listOf("world1", "world2", "ll_shared1", "ll_disabled", "bed_shared")
        listOf("ll", "ir").forEach { id ->
            val suggestions = destinationsProvider.getDestinationById(id)
                .suggestDestinations(player, null)
                .map { it.destinationString() }
            assertTrue(suggestions.containsAll(expected), "$id suggestions $suggestions missing some of $expected")
        }
    }

    // region Last location destination

    @Test
    fun `Last location for non-player entity is world spawn`() {
        val zombie = Bukkit.getWorld("world1")!!.spawnEntity(spawn("world1"), EntityType.ZOMBIE)
        assertDestination(spawn("world2"), "ll:world2", zombie)
    }

    @Test
    fun `Last location within the same world is world spawn`() {
        setProfile(WORLD, "world1", LAST_LOCATION, loc("world1"))
        assertDestination(spawn("world1"), "ll:world1")
    }

    @Test
    fun `Last location for ungrouped world uses world profile`() {
        val lastLocation = loc("world2")
        setProfile(WORLD, "world2", LAST_LOCATION, lastLocation)
        assertDestination(lastLocation, "ll:world2")
    }

    @Test
    fun `Last location falls back to world spawn when nothing is saved`() {
        assertDestination(spawn("world2"), "ll:world2")
        assertDestination(spawn("ll_shared2"), "ll:ll_shared2")
    }

    @Test
    fun `Last location from outside sharing group uses group profile`() {
        val groupLocation = loc("ll_shared1")
        setProfile(GROUP, "ll_group", LAST_LOCATION, groupLocation)
        setProfile(WORLD, "ll_shared2", LAST_LOCATION, loc("ll_shared2"))
        assertDestination(groupLocation, "ll:ll_shared2")
    }

    @Test
    fun `Last location within sharing group uses world profile`() {
        assertTrue(player.teleport(spawn("ll_shared1")))
        val worldLocation = loc("ll_shared2")
        setProfile(GROUP, "ll_group", LAST_LOCATION, loc("ll_shared1"))
        setProfile(WORLD, "ll_shared2", LAST_LOCATION, worldLocation)
        assertDestination(worldLocation, "ll:ll_shared2")
    }

    @Test
    fun `Last location for group with last_location disabled is world spawn`() {
        setProfile(WORLD, "ll_disabled", LAST_LOCATION, loc("ll_disabled"))
        assertDestination(spawn("ll_disabled"), "ll:ll_disabled")
    }

    @Test
    fun `Last location ignores group when last_location optional share is inactive`() {
        inventoriesConfig.activeOptionalShares = Sharables.noneOf()
        Sharables.recalculateEnabledShares()

        val worldLocation = loc("ll_shared2")
        setProfile(GROUP, "ll_group", LAST_LOCATION, loc("ll_shared1"))
        setProfile(WORLD, "ll_shared2", LAST_LOCATION, worldLocation)
        assertDestination(worldLocation, "ll:ll_shared2")
    }

    // endregion

    // region Inventories respawn destination

    @Test
    fun `Inventories respawn for non-player entity is world spawn`() {
        val zombie = Bukkit.getWorld("world1")!!.spawnEntity(spawn("world1"), EntityType.ZOMBIE)
        assertDestination(spawn("world2"), "ir:world2", zombie)
    }

    @Test
    fun `Inventories respawn falls back to world spawn when no respawn location is saved`() {
        assertDestination(spawn("world2"), "ir:world2")
        assertDestination(spawn("bed_shared"), "ir:bed_shared")
    }

    @Test
    fun `Inventories respawn for ungrouped world uses world profile`() {
        val respawn = loc("world2")
        setProfile(WORLD, "world2", BED_SPAWN, respawn)
        assertDestination(respawn, "ir:world2")
    }

    @Test
    fun `Inventories respawn for group sharing bed_spawn uses group profile`() {
        val respawn = loc("bed_shared")
        setProfile(GROUP, "bed_group", BED_SPAWN, respawn)
        setProfile(WORLD, "bed_shared", BED_SPAWN, loc("bed_shared", 99.0))
        assertDestination(respawn, "ir:bed_shared")
    }

    // endregion

    private fun <T : Any> service(clazz: Class<T>): T =
        assertNotNull(serviceLocator.getService(clazz), "${clazz.simpleName} is not available as a service")

    private fun spawn(worldName: String): Location = Bukkit.getWorld(worldName)!!.spawnLocation

    /** A location distinct from the world's spawn, so assertions can tell them apart. */
    private fun loc(worldName: String, offset: Double = 0.0) =
        Location(Bukkit.getWorld(worldName), 12.0 + offset, 70.0, -34.0 + offset, 90f, 45f)

    private fun parse(destination: String): DestinationInstance<*, *> =
        destinationsProvider.parseDestination(destination)
            .getOrThrow { AssertionError("Failed to parse $destination: ${it.failureMessage}") }

    private fun assertDestination(expected: Location, destination: String, teleportee: Entity = player) =
        assertLocationEquals(expected, parse(destination).getLocation(teleportee).orNull)

    // Profiles are served from the cache, so setting a value is immediately visible to destinations
    private fun <T> setProfile(type: ContainerType, name: String, sharable: Sharable<T>, value: T) =
        profileStores.getStore(type).getContainer(name).getPlayerProfileNow(player).set(sharable, value)
}
