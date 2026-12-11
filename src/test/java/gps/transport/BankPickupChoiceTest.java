package gps.transport;

import gps.HybridPageFillTest;
import gps.ShortestPathConfig;
import gps.WorldPointUtil;
import gps.pathfinder.PathStep;
import gps.pathfinder.PathfinderConfig;
import gps.pathfinder.TestPathfinderConfig;
import gps.transport.parser.TsvParser;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.gameval.ItemID;
import org.junit.Test;
import org.mockito.Mockito;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * What a bank step tells the player to withdraw for a row's item requirements. A requirement of
 * quantity 0 means the row is barred while carrying the item: it is never something to withdraw.
 */
public class BankPickupChoiceTest
{
	private static final String HEADER = "# Origin\tDestination\tmenuOption menuTarget objectID\tSkills\tItems\tQuests\tVarbits\tVarPlayers\tDuration\tDisplay info\n";
	private static final int BANK = WorldPointUtil.packWorldPoint(3185, 3436, 0);
	private static final int LANDING = WorldPointUtil.packWorldPoint(3213, 3424, 0);

	private static Transport row(String items)
	{
		return new Transport(new TsvParser().parse(HEADER
			+ "3185 3436 0\t3213 3424 0\tCast Spell 1\t\t" + items + "\t\t\t\t3\t\n").get(0), TransportType.TRANSPORT);
	}

	private static List<String> pickup(Transport transport, Item... bank)
	{
		Client client = client();
		PathfinderConfig config = new TestPathfinderConfig(client, Mockito.mock(ShortestPathConfig.class));
		List<PathStep> path = List.of(new PathStep(BANK, false, 0), new PathStep(LANDING, true, 6));
		return BankPickupRequirements.compute(client, bank, config, (a, b) -> Set.of(transport), Set.of(BANK), path, 0).phrases;
	}

	@Test
	public void anItemThatMustNotBeCarriedIsNeverWithdrawn()
	{
		Transport noMap = row("SKAVID_MAP=0");

		assertEquals("the bank's skavid map is not a pickup", List.of(), pickup(noMap, new Item(ItemID.SKAVIDMAP, 1)));
		assertTrue("not carrying it satisfies the row", BankPickupRequirements.transportSatisfiedBy(noMap, Map.of()));
		assertFalse("carrying it bars the row", BankPickupRequirements.transportSatisfiedBy(noMap, Map.of(ItemID.SKAVIDMAP, 1)));
	}

	/** A logged-in client with nothing on the player; item names read "Item <id>". */
	private static Client client()
	{
		final Thread clientThread = Thread.currentThread();
		return (Client) Proxy.newProxyInstance(Client.class.getClassLoader(), new Class<?>[]{Client.class},
			(proxy, method, args) ->
			{
				switch (method.getName())
				{
					case "getGameState":
						return GameState.LOGGED_IN;
					case "getClientThread":
						return clientThread;
					case "getBoostedSkillLevel":
						return 99;
					case "getItemDefinition":
						ItemComposition item = Mockito.mock(ItemComposition.class);
						Mockito.when(item.getName()).thenReturn("Item " + args[0]);
						return item;
					default:
						return HybridPageFillTest.defaultValue(method.getReturnType());
				}
			});
	}
}
