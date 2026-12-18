package gps.pathfinder;

import gps.ShortestPathConfig;
import gps.WorldPointUtil;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.api.gameval.VarbitID;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

/**
 * Who can bank at the three Lunar Isle booths (OSRS Wiki: Seal of Passage, Lunar Isle bank, Dream Mentor):
 * a character carrying the seal, worn or in the inventory (a banked seal does not count), once
 * Lunar Diplomacy has reached the island; any character once the elite Fremennik diary is complete;
 * and after Dream Mentor, anyone at 'Birds-Eye' Jack's east booth.
 */
public class LunarBankAccessTest
{
	private static final int JACK = 2099;
	private static final int OTHER_BANK = WorldPointUtil.packWorldPoint(3185, 3436, 0);

	private final Client client = mock(Client.class, withSettings().stubOnly());
	private final ItemContainer inventory = mock(ItemContainer.class, withSettings().stubOnly());
	private final ItemContainer equipment = mock(ItemContainer.class, withSettings().stubOnly());
	private final Item[] seal = {new Item(ItemID.LUNAR_SEAL_OF_PASSAGE, 1)};
	private final Item[] none = new Item[0];
	private QuestState mentor = QuestState.IN_PROGRESS;

	@Test
	public void eachBoothFollowsTheCharactersSealDiaryAndQuests()
	{
		when(client.getGameState()).thenReturn(GameState.LOGGED_IN);
		when(client.getItemContainer(InventoryID.INV)).thenReturn(inventory);
		when(client.getItemContainer(InventoryID.WORN)).thenReturn(equipment);
		when(inventory.getItems()).thenReturn(none);
		when(equipment.getItems()).thenReturn(none);
		when(client.getVarbitValue(VarbitID.LUNAR_QUEST_MAIN)).thenReturn(190);
		TestPathfinderConfig config = new TestPathfinderConfig(client, new ShortestPathConfig() { })
		{
			@Override
			public QuestState getQuestState(Quest quest)
			{
				return quest == Quest.DREAM_MENTOR ? mentor : QuestState.FINISHED;
			}
		};
		config.setBankSnapshot(seal);
		assertBooths(config, "a banked seal stays in the bank", false, false);
		mentor = QuestState.FINISHED;
		assertBooths(config, "Jack banks without a seal after Dream Mentor", false, true);
		mentor = QuestState.NOT_STARTED;
		when(inventory.getItems()).thenReturn(seal);
		assertBooths(config, "seal in the inventory", true, true);
		when(inventory.getItems()).thenReturn(none);
		when(equipment.getItems()).thenReturn(seal);
		assertBooths(config, "seal worn", true, true);
		when(equipment.getItems()).thenReturn(none);
		when(client.getVarbitValue(VarbitID.FREMENNIK_DIARY_ELITE_COMPLETE)).thenReturn(1);
		assertBooths(config, "the completed elite diary waives the seal", true, true);
		when(client.getVarbitValue(VarbitID.FREMENNIK_DIARY_ELITE_COMPLETE)).thenReturn(0);

		when(inventory.getItems()).thenReturn(seal);
		when(client.getVarbitValue(VarbitID.LUNAR_QUEST_MAIN)).thenReturn(124);
		assertBooths(config, "Lunar Diplomacy has not reached the island", false, false);
		when(client.getVarbitValue(VarbitID.LUNAR_QUEST_MAIN)).thenReturn(125);
		assertBooths(config, "first island visit, seal carried", true, true);
		when(inventory.getItems()).thenReturn(none);
		assertBooths(config, "first island visit, no seal", false, false);
	}

	private static void assertBooths(PathfinderConfig config, String state, boolean sirsal, boolean jack)
	{
		config.refresh();
		var search = config.copyForParallelSearch();
		assertEquals(state + ": an ungated bank", false, config.bankUnusable(OTHER_BANK));
		for (int x = 2097; x <= JACK; x++)
		{
			int tile = WorldPointUtil.packWorldPoint(x, 3919, 0);
			boolean expected = x == JACK ? jack : sirsal;
			assertEquals(state + ": booth " + x, expected, config.bankAccessible(tile));
			assertEquals(state + ": booth " + x + " in a search copy", expected, search.bankAccessible(tile));
			assertEquals(state + ": booth " + x + " for nearest bank", !expected, config.bankUnusable(tile));
		}
	}
}
