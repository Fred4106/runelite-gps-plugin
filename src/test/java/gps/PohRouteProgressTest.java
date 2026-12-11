package gps;

import gps.pathfinder.PathStep;
import gps.transport.Transport;
import gps.transport.TransportType;
import java.util.List;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.Player;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.when;

/**
 * Inside the player's house the live tile sits in the y 7040 template band (the room below is a
 * real one, 1947,7109,1), while every route holds the house as its landing tile in the y 5696 band.
 * Routing and progress must place the player on that landing whenever the loaded scene is the
 * house, or the directions stall on the step that teleported them in. Adapted from PR 37's
 * PohRouteProgressTest (capeArrivalAdvancesToNexusAndAReplanStartsInside and
 * anotherInstanceAndAnUnrelatedHouseNeverClaimTheNextLeg), without its visit tracking: the rule
 * depends only on the loaded scene, never on which route is displayed.
 */
@RunWith(MockitoJUnitRunner.Silent.class)
public class PohRouteProgressTest
{
	private static final int START = WorldPointUtil.packWorldPoint(2969, 3224, 0);
	private static final int GE = WorldPointUtil.packWorldPoint(3165, 3479, 0);
	private static final int ROOM = WorldPointUtil.packWorldPoint(1947, 7109, 1);
	// The transport data's house tile, where every house route enters and leaves.
	private static final int LANDING = WorldPointUtil.packWorldPoint(1923, 5709, 0);
	// A real house template region (see PlayerOwnedHouse.TEMPLATE_REGIONS) and one that is not.
	private static final int HOUSE_REGION = 7791;
	private static final int OTHER_REGION = 1234;
	private static final Transport CAPE = new Transport.TransportBuilder().type(TransportType.TELEPORTATION_ITEM)
		.displayInfo("Construction cape: Tele to POH").destination(LANDING).itemRequirements("9789=1||9790=1").build();
	private static final Transport NEXUS = new Transport.TransportBuilder().type(TransportType.TELEPORTATION_PORTAL_POH)
		.displayInfo("Portal Nexus: Grand Exchange").origin(LANDING).destination(GE).objectInfo("Teleport Portal Nexus 33408").build();

	@Mock
	private Client client;
	@Mock
	private Player player;
	@Mock
	private WorldView view;
	@InjectMocks
	private ShortestPathPlugin plugin;
	private RouteDirectionsOverlay hud;
	private RouteOption route;

	@Before
	public void setUp()
	{
		when(client.getLocalPlayer()).thenReturn(player);
		when(client.getWorldView(WorldView.TOPLEVEL)).thenReturn(view);
		when(player.getWorldView()).thenReturn(view);
		when(view.getId()).thenReturn(WorldView.TOPLEVEL);
		hud = new RouteDirectionsOverlay(client, plugin);
		// Cape to the house, the nexus to the Grand Exchange, then a short walk. The costs are
		// cumulative, as a search leaves them, so the ETA table needs no directions.
		route = new RouteOption(List.of(new PathStep(START, false, 0), new PathStep(LANDING, false, 8),
			new PathStep(GE, false, 16), new PathStep(WorldPointUtil.packWorldPoint(3165, 3482, 0), false, 22)),
			List.of(CAPE.method(), NEXUS.method()), List.of(1, 2), List.of(4, 3), 22, 22, true, Set.of(),
			List.of(0, 0), 1);
		outside(START);
	}

	private void outside(int packed)
	{
		when(view.isInstance()).thenReturn(false);
		when(view.getBaseX()).thenReturn(WorldPointUtil.unpackWorldX(packed));
		when(view.getBaseY()).thenReturn(WorldPointUtil.unpackWorldY(packed));
		when(player.getLocalLocation()).thenReturn(new LocalPoint(0, 0, WorldView.TOPLEVEL));
	}

	private void inRoom(int region)
	{
		when(view.isInstance()).thenReturn(true);
		when(view.getMapRegions()).thenReturn(new int[]{region});
		// Template chunk (1944,7104) on plane 1; the player stands 3,5 tiles into it: 1947,7109,1.
		when(view.getInstanceTemplateChunks()).thenReturn(new int[][][]{{{(1 << 24) | (243 << 14) | (888 << 3)}}});
		when(player.getLocalLocation()).thenReturn(new LocalPoint(3 << 7, 5 << 7, WorldView.TOPLEVEL));
	}

	private int progress()
	{
		hud.updateProgress(route, List.of());
		return hud.reachedIndexFor(route);
	}

	@Test
	public void arrivingInTheHouseAdvancesToTheNexusAndAReplanStartsInside()
	{
		assertEquals(0, progress());
		assertEquals(START, plugin.altStart());

		inRoom(HOUSE_REGION);
		assertEquals("the cape step is done, the nexus is next", 1, progress());
		assertEquals(LANDING, plugin.getPlayerLocation());
		assertEquals("a new route from here starts at the house's exits", LANDING, plugin.altStart());

		outside(GE);
		assertEquals(2, progress());
		assertEquals(GE, plugin.altStart());
	}

	@Test
	public void anotherInstanceKeepsTheRealTile()
	{
		inRoom(OTHER_REGION);
		assertEquals(ROOM, plugin.getPlayerLocation());
		assertEquals(ROOM, plugin.altStart());
		assertEquals(0, progress());
	}
}
