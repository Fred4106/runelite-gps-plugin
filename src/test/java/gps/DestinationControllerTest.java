package gps;

import com.google.gson.Gson;
import gps.pathfinder.PathfinderConfig;
import java.util.Set;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.ui.overlay.worldmap.WorldMapPointManager;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Plan step L36: the destination, out of the plugin class. A pin records where the player
 * stands, the target, its source and a fresh one-way budget, arms the journey and resets the
 * off-route tracker; a clear forgets everything and keeps the catalog streaming; without a
 * player position nothing changes; a round-trip category keeps its flag past the target setter
 * and recomputes at once, and the next ordinary pin drops it; a round trip comes back to where it
 * was set from however often it regenerates; find-closest appends the category's
 * sites to the current targets; a recalculation moves the start, drops the pick and regenerates.
 */
@RunWith(MockitoJUnitRunner.class)
public class DestinationControllerTest
{
	private static final int HERE = WorldPointUtil.packWorldPoint(3200, 3200, 0);
	private static final int THERE = WorldPointUtil.packWorldPoint(3210, 3205, 0);
	private static final int BANK = WorldPointUtil.packWorldPoint(3185, 3436, 0);

	@Mock
	ShortestPathPlugin plugin;
	@Mock
	ClientThread clientThread;
	@Mock
	ShortestPathConfig config;
	@Mock
	ConfigManager configManager;
	@Mock
	AlternativeRoutesService service;
	@Mock
	PathfinderConfig pathfinderConfig;
	@Mock
	WorldMapPointManager mapPoints;
	@Mock
	Client client;

	private RouteSession session;
	private RouteController routes;
	private WorldMapMarker marker;
	private OffRouteTracker offRoute;
	private JourneyTracker journey;
	private DestinationController destination;

	@Before
	public void setUp()
	{
		lenient().doAnswer(i ->
		{
			((Runnable) i.getArgument(0)).run();
			return null;
		}).when(clientThread).invoke(any(Runnable.class));
		lenient().doAnswer(i ->
		{
			((Runnable) i.getArgument(0)).run();
			return null;
		}).when(clientThread).invokeLater(any(Runnable.class));
		when(plugin.getClientThread()).thenReturn(clientThread);
		when(plugin.getGpsConfig()).thenReturn(config);
		when(config.defaultRouteCount()).thenReturn(10);
		lenient().when(plugin.getPathfinderConfig()).thenReturn(pathfinderConfig);
		lenient().when(plugin.getPlayerLocation()).thenReturn(HERE);
		// The route controller reads the destination through the plugin's delegates.
		lenient().when(plugin.getPathTargets()).thenAnswer(i -> destination.targets());
		lenient().when(plugin.roundTripReturnTile()).thenAnswer(i -> destination.returnTile());
		lenient().when(plugin.altStart()).thenReturn(HERE);

		ChoiceStore choices = new ChoiceStore(() -> configManager, Gson::new, "gps");
		session = new RouteSession();
		routes = new RouteController(plugin, session, new MethodExclusions(choices, DestinationControllerTest::noop), choices,
			new PluginMessageBridge(plugin, () -> null));
		routes.start(service);
		marker = new WorldMapMarker(() -> mapPoints);
		offRoute = new OffRouteTracker();
		journey = new JourneyTracker();
		destination = new DestinationController(plugin, session, routes, marker, offRoute, journey);
	}

	@Test
	public void aPinRecordsTheDestinationAndArmsTheJourney()
	{
		session.begin(HERE, Set.of(BANK));
		destination.pin(THERE);

		assertEquals(HERE, destination.start());
		assertEquals(Set.of(THERE), destination.targets());
		assertTrue(destination.hasTargets());
		assertEquals("map pin", destination.source());
		assertFalse(destination.isRoundTrip());
		assertEquals("the pin sits on the target", THERE, marker.pinnedTile());
		assertEquals("a fresh destination starts at the default cost band", RouteSession.DEFAULT_COST_MULTIPLE, session.costMultiple());
		verify(pathfinderConfig).refresh();
		verify(pathfinderConfig).filterLocations(Set.of(THERE), false);
		assertEquals("the journey is armed, not started", 0, journey.elapsedMillis(1000));
	}

	@Test
	public void aClearForgetsEverythingAndKeepsTheCatalogStreaming()
	{
		destination.pin(THERE);
		destination.clear();

		assertEquals(WorldPointUtil.UNDEFINED, destination.start());
		assertTrue(destination.targets().isEmpty());
		assertNull(destination.source());
		assertEquals(WorldPointUtil.UNDEFINED, marker.pinnedTile());
		verify(service).generate(eq(WorldPointUtil.UNDEFINED), eq(Set.of()), any(), any(), anyInt(), anyInt(), anyInt(), any());
	}

	@Test
	public void withoutAPlayerPositionNothingChanges()
	{
		when(plugin.getPlayerLocation()).thenReturn(WorldPointUtil.UNDEFINED);
		destination.pin(THERE);
		assertTrue(destination.targets().isEmpty());
		assertEquals(WorldPointUtil.UNDEFINED, marker.pinnedTile());
		verify(pathfinderConfig, never()).refresh();
	}

	@Test
	public void aRoundTripCategoryKeepsItsFlagAndRecomputesAtOnce()
	{
		destination.setNearestCategory(Set.of(BANK, THERE), "nearest bank", true);
		assertTrue(destination.isRoundTrip());
		assertEquals(Set.of(BANK, THERE), destination.targets());
		assertEquals("nearest bank", destination.source());
		assertEquals("a category has no single tile to pin", WorldPointUtil.UNDEFINED, marker.pinnedTile());
		verify(service, times(1)).generate(eq(HERE), eq(Set.of(BANK, THERE)), any(), any(), anyInt(), anyInt(), eq(HERE), any());

		destination.pin(THERE);
		assertFalse("an ordinary destination is one-way again", destination.isRoundTrip());
		destination.setNearestCategory(Set.of(), "nothing", true);
		assertEquals("an empty category is ignored", Set.of(THERE), destination.targets());
	}

	/**
	 * A round trip comes back to where the player stood when it was set. A refresh or an off-route
	 * recalculation regenerates from wherever the player is now, and used to make that the new
	 * home, so every reroute moved the way back. Home holds until the trip ends or the player
	 * sets a new destination.
	 */
	@Test
	public void aRoundTripKeepsItsHomeWhenItRegeneratesFromElsewhere()
	{
		destination.setNearestCategory(Set.of(BANK), "nearest bank", true);
		verify(service).generate(eq(HERE), eq(Set.of(BANK)), any(), any(), anyInt(), anyInt(), eq(HERE), any());

		int elsewhere = WorldPointUtil.packWorldPoint(3250, 3250, 0);
		when(plugin.getPlayerLocation()).thenReturn(elsewhere);
		when(plugin.altStart()).thenReturn(elsewhere);
		destination.recalculateFrom(elsewhere, Set.of(BANK));
		routes.recompute();
		verify(service, times(2)).generate(eq(elsewhere), eq(Set.of(BANK)), any(), any(), anyInt(), anyInt(), eq(HERE), any());
		assertEquals(HERE, destination.returnTile());

		destination.pin(THERE);
		assertEquals("an ordinary destination has no way back", WorldPointUtil.UNDEFINED, destination.returnTile());
		destination.setNearestCategory(Set.of(BANK), "nearest bank", true);
		assertEquals("a new round trip starts from where the player is now", elsewhere, destination.returnTile());
	}

	/**
	 * Opening the bank during a round trip means the way out is done: from then on every
	 * regeneration (an off-route recalculation, a refresh) plans one-way home instead of sending
	 * the player to a bank again. Before the bank opens it stays a round trip to the same home.
	 */
	@Test
	public void aRoundTripGoesOneWayHomeOnceTheBankOpens()
	{
		destination.setNearestCategory(Set.of(BANK), "nearest bank (and back)", true);
		int onTheWay = WorldPointUtil.packWorldPoint(3190, 3300, 0);
		when(plugin.getPlayerLocation()).thenReturn(onTheWay);
		when(plugin.altStart()).thenReturn(onTheWay);
		destination.recalculateFrom(onTheWay, Set.of(BANK));
		verify(service).generate(eq(onTheWay), eq(Set.of(BANK)), any(), any(), anyInt(), anyInt(), eq(HERE), any());

		when(plugin.getPlayerLocation()).thenReturn(BANK);
		when(plugin.altStart()).thenReturn(BANK);
		destination.bankOpened();
		assertFalse(destination.isRoundTrip());
		assertEquals(Set.of(HERE), destination.targets());
		assertEquals("the pin sits on home", HERE, marker.pinnedTile());
		assertEquals("nearest bank (and back)", destination.source());
		routes.recompute();
		verify(service).generate(eq(BANK), eq(Set.of(HERE)), any(), any(), anyInt(), anyInt(), eq(WorldPointUtil.UNDEFINED), any());

		destination.bankOpened();
		assertEquals("a second bank opening changes nothing", Set.of(HERE), destination.targets());
		destination.setNearestCategory(Set.of(BANK), "nearest bank (and back)", true);
		assertTrue("a new destination is a round trip again", destination.isRoundTrip());
		assertEquals(BANK, destination.returnTile());
	}

	/** The way home of a bank trip still resumes the destination the trip replaced on arrival. */
	@Test
	public void aBankRoundTripStillResumesAfterTheWayHome()
	{
		when(plugin.getEngineBankTiles()).thenReturn(Set.of(BANK));
		when(plugin.getClient()).thenReturn(client);
		destination.pin(THERE);
		destination.goToNearest(nearest("bank_round_trip"));
		destination.bankOpened();
		assertEquals(Set.of(HERE), destination.targets());

		destination.arrived();
		assertEquals(Set.of(THERE), destination.targets());
	}

	@Test
	public void findClosestAppendsTheCategoryToTheCurrentTargets()
	{
		when(pathfinderConfig.getDestinations("bank")).thenReturn(Set.of(BANK));
		destination.pin(THERE);
		destination.findClosest("bank");
		assertEquals(Set.of(THERE, BANK), destination.targets());
	}

	/** Nearest bank and the bank map icon skip the booths this character cannot use, judged after the refresh; a pin is kept. */
	@Test
	public void bankPicksDropTheBoothsTheCharacterCannotUseAfterRefreshing()
	{
		int jack = WorldPointUtil.packWorldPoint(2099, 3919, 0);
		int sirsal = WorldPointUtil.packWorldPoint(2097, 3919, 0);
		boolean[] refreshed = {false};
		lenient().doAnswer(i -> refreshed[0] = true).when(pathfinderConfig).refresh();
		lenient().when(pathfinderConfig.bankUnusable(sirsal)).thenAnswer(i -> refreshed[0]);
		when(pathfinderConfig.getDestinations("bank")).thenReturn(Set.of(jack, sirsal));
		when(plugin.getEngineBankTiles()).thenReturn(Set.of(jack, sirsal));
		destination.findClosest("bank");
		assertEquals(Set.of(jack), destination.targets());
		for (String id : new String[]{"bank", "bank_round_trip"})
		{
			destination.goToNearest(nearest(id));
			assertTrue(id, destination.targets().contains(jack));
			assertFalse(id, destination.targets().contains(sirsal));
		}

		destination.pin(sirsal);
		destination.findClosest("bank");
		assertTrue("a bank pick appended to a pin keeps the pin", destination.targets().contains(sirsal));
		destination.pin(sirsal);
		assertEquals("a pin is never vetted", Set.of(sirsal), destination.targets());
	}

	@Test
	public void aRecalculationMovesTheStartDropsThePickAndRegenerates()
	{
		destination.pin(THERE);
		int elsewhere = WorldPointUtil.packWorldPoint(3250, 3250, 0);
		destination.recalculateFrom(elsewhere, Set.of(THERE));
		assertEquals(elsewhere, destination.start());
		verify(service).generate(eq(elsewhere), eq(Set.of(THERE)), any(), any(), anyInt(), anyInt(), anyInt(), any());
	}

	private static Destinations.NearestOption nearest(String id)
	{
		return Destinations.NEAREST_OPTIONS.stream().filter(o -> o.id.equals(id)).findFirst().orElseThrow();
	}

	/** A player suggestion: the destination a nearest-bank trip replaced is resumed at the bank. */
	@Test
	public void aBankTripResumesTheDestinationItReplacedOnArrival()
	{
		when(plugin.getEngineBankTiles()).thenReturn(Set.of(BANK));
		when(plugin.getClient()).thenReturn(client);
		destination.pin(THERE);

		destination.goToNearest(nearest("bank"));
		assertTrue("the bank trip targets the engine's banks", destination.targets().contains(BANK));
		assertEquals("nearest bank", destination.source());

		destination.arrived();
		assertEquals("the pin is back", Set.of(THERE), destination.targets());
		assertEquals("map pin", destination.source());
		assertEquals(THERE, marker.pinnedTile());
		verify(client).addChatMessage(eq(ChatMessageType.GAMEMESSAGE), eq(""), anyString(), eq(null));

		destination.arrived();
		assertTrue("arriving at the resumed destination just clears it", destination.targets().isEmpty());
	}

	@Test
	public void anotherDestinationDuringTheTripCancelsTheResume()
	{
		when(plugin.getEngineBankTiles()).thenReturn(Set.of(BANK));
		destination.pin(THERE);
		destination.goToNearest(nearest("bank"));
		int elsewhere = WorldPointUtil.packWorldPoint(3250, 3250, 0);
		destination.pin(elsewhere);

		destination.arrived();
		assertTrue(destination.targets().isEmpty());
		verify(plugin, never()).getClient();
	}

	@Test
	public void aBankTripWithNothingActiveJustArrives()
	{
		when(plugin.getEngineBankTiles()).thenReturn(Set.of(BANK));
		destination.goToNearest(nearest("bank"));
		destination.arrived();
		assertTrue(destination.targets().isEmpty());
		verify(plugin, never()).getClient();
	}

	@Test
	public void andBackDuringTheTripStillResumesTheOriginal()
	{
		when(plugin.getEngineBankTiles()).thenReturn(Set.of(BANK));
		when(plugin.getClient()).thenReturn(client);
		destination.pin(THERE);
		destination.goToNearest(nearest("bank"));
		destination.goToNearest(nearest("bank_round_trip"));
		assertTrue(destination.isRoundTrip());

		destination.arrived();
		assertEquals(Set.of(THERE), destination.targets());
		assertFalse("the resumed pin is one-way, as it was", destination.isRoundTrip());
	}

	@Test
	public void anotherPluginsNewTargetForgetsTheTrip()
	{
		when(plugin.getEngineBankTiles()).thenReturn(Set.of(BANK));
		destination.pin(THERE);
		destination.goToNearest(nearest("bank"));
		destination.forgetBankTrip();

		destination.arrived();
		assertTrue(destination.targets().isEmpty());
		verify(plugin, never()).getClient();
	}

	@Test
	public void aNonBankNearestOptionStartsNoTrip()
	{
		destination.pin(THERE);
		destination.goToNearest(nearest("altar"));
		assertEquals("nearest altar", destination.source());

		destination.arrived();
		assertTrue(destination.targets().isEmpty());
		verify(plugin, never()).getClient();
	}

	/** A no-op callback (checkstyle wants a block's braces on their own lines, so no inline lambda). */
	private static void noop()
	{
	}

	@Test
	public void aBankClickAddsAStopOnlyWithARouteUnderWay()
	{
		assertFalse("nothing set", destination.bankClickAddsStop());
		destination.pin(THERE);
		assertTrue("a pin resumes after the bank", destination.bankClickAddsStop());
		destination.clear();
		assertFalse(destination.bankClickAddsStop());
	}
}
