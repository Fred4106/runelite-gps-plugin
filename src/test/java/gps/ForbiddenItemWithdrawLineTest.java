package gps;

import gps.pathfinder.PathStep;
import gps.pathfinder.PathfinderConfig;
import gps.transport.Transport;
import gps.transport.TransportType;
import java.util.List;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.ItemComposition;
import org.junit.Test;
import org.mockito.Mockito;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

/**
 * An item requirement of quantity 0 bars a row while the player carries the item (SKAVID_MAP=0 on
 * the cave rows). The bank pickup already never asks the bank for such an item; the directions'
 * withdraw list named it all the same, telling the player to fetch the one thing the row forbids.
 */
public class ForbiddenItemWithdrawLineTest
{
	private static final int SKAVID_MAP = 2376;
	private static final int LAW_RUNE = 563;
	private static final int START = WorldPointUtil.packWorldPoint(3200, 3200, 0);
	private static final int END = WorldPointUtil.packWorldPoint(2523, 3070, 0);

	@Test
	public void theWithdrawListLeavesOutAnItemTheRowForbids()
	{
		assertEquals(List.of("Law rune — Cave"), lines(SKAVID_MAP + "=0&" + LAW_RUNE + "=1"));
	}

	@Test
	public void aRowThatOnlyForbidsAnItemHasNothingToWithdraw()
	{
		List<String> lines = lines(SKAVID_MAP + "=0");
		assertTrue("nothing to fetch: " + lines, lines.isEmpty());
	}

	private static List<String> lines(String items)
	{
		ShortestPathPlugin plugin = Mockito.mock(ShortestPathPlugin.class, Mockito.withSettings().lenient());
		Client client = Mockito.mock(Client.class, Mockito.withSettings().lenient());
		PathfinderConfig config = Mockito.mock(PathfinderConfig.class, Mockito.withSettings().lenient());
		when(plugin.getClient()).thenReturn(client);
		when(plugin.getPathfinderConfig()).thenReturn(config);
		name(client, SKAVID_MAP, "Skavid map");
		name(client, LAW_RUNE, "Law rune");
		Transport row = new Transport.TransportBuilder().type(TransportType.TRANSPORT).displayInfo("Cave")
			.origin(START).destination(END).itemRequirements(items).build();
		when(config.transportsOnEdge(anyInt(), anyInt())).thenReturn(List.of(row));

		TeleportMethod cave = row.method();
		List<PathStep> path = List.of(new PathStep(START, true), new PathStep(END, true));
		RouteOption route = new RouteOption(path, List.of(cave), List.of(1), List.of(5),
			100, 90, true, Set.of(cave), List.of(0), 0);
		return RouteDirections.pickupLines(plugin, route);
	}

	private static void name(Client client, int id, String name)
	{
		ItemComposition item = Mockito.mock(ItemComposition.class, Mockito.withSettings().lenient());
		when(item.getName()).thenReturn(name);
		when(client.getItemDefinition(id)).thenReturn(item);
	}
}
