package gps;

import gps.transport.TransportType;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import org.junit.Test;

import static gps.transport.TransportType.FAIRY_RING;
import static gps.transport.TransportType.SPIRIT_TREE;
import static gps.transport.TransportType.TELEPORTATION_ITEM;
import static gps.transport.TransportType.TELEPORTATION_SPELL;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

/** The row of an open travel menu that the route's next method picks, matched on the text the menu draws. */
public class NetworkMenuRowsTest
{
	private final Client client = mock(Client.class);

	private Widget row(String text)
	{
		Widget row = mock(Widget.class);
		when(row.getText()).thenReturn(text);
		return row;
	}

	private Widget group(int id, Widget... rows)
	{
		Widget group = mock(Widget.class);
		when(client.getWidget(id)).thenReturn(group);
		when(group.getDynamicChildren()).thenReturn(rows);
		return group;
	}

	private Widget target(TransportType type, String label)
	{
		return NetworkMenuRows.find(client, new TeleportMethod(type, label, 0));
	}

	@Test
	public void theScrollBookEntryIsMatchedOnItsWholeName()
	{
		Widget book = mock(Widget.class);
		when(client.getWidget(InterfaceID.Bookofscrolls.CONTENTS)).thenReturn(book);
		Widget other = mock(Widget.class);
		when(other.getName()).thenReturn("<col=FF981F>Key Master teleport scroll (other)");
		Widget keyMaster = mock(Widget.class);
		when(keyMaster.getName()).thenReturn("<col=FF981F>Key Master teleport scroll");
		when(book.getStaticChildren()).thenReturn(new Widget[]{other, keyMaster});
		String label = "Master scroll book: Key master teleport";
		assertSame(keyMaster, target(TELEPORTATION_ITEM, label));
		assertNull("a spell is not a book entry", target(TELEPORTATION_SPELL, label));
		assertNull(target(TELEPORTATION_ITEM, "Key master teleport"));
		assertNull(target(TELEPORTATION_ITEM, "Master scroll book: Key"));
		when(keyMaster.isHidden()).thenReturn(true);
		assertNull(target(TELEPORTATION_ITEM, label));
		when(keyMaster.isHidden()).thenReturn(false);
		when(book.isHidden()).thenReturn(true);
		assertNull("the book is closed", target(TELEPORTATION_ITEM, label));
	}

	@Test
	public void theFairyRingCodeIsFoundInTheFavouritesFirstThenTheLog()
	{
		Widget favourites = mock(Widget.class);
		when(client.getWidget(InterfaceID.FairyringsLog.FAVES)).thenReturn(favourites);
		Widget favourite = row("C K S");
		Widget[] faves = {row("A J R"), favourite};
		when(favourites.getStaticChildren()).thenReturn(faves);
		Widget logged = row("C K S");
		group(InterfaceID.FairyringsLog.CONTENTS, row("C K R"), logged);
		assertSame(favourite, target(FAIRY_RING, "C K S"));
		when(favourites.isHidden()).thenReturn(true);
		assertSame(logged, target(FAIRY_RING, "C K S"));
		assertNull(target(FAIRY_RING, "D K S"));
	}

	@Test
	public void theSpiritTreeRowIsAnEnabledExactDestinationInEitherLayout()
	{
		for (int options : new int[]{InterfaceID.Menu.LJ_LAYER1, InterfaceID.MenuNew.TEXT})
		{
			reset(client);
			String key = options == InterfaceID.Menu.LJ_LAYER1 ? "<col=735a28>" : "<col=ffffff>";
			Widget house = row(key + "C</col>: Your house (Rimmington)");
			Widget gnome = row(key + "1</col>: Tree Gnome Village");
			group(options, gnome, house, row(key + "7</col>: <col=5f5f5f>Port Sarim"));
			assertSame(house, target(SPIRIT_TREE, "C: Your house"));
			assertSame(gnome, target(SPIRIT_TREE, "1: Tree Gnome Village"));
			assertNull("a greyed tree", target(SPIRIT_TREE, "7: Port Sarim"));
			assertNull(target(SPIRIT_TREE, "C: House"));
			when(house.isHidden()).thenReturn(true);
			assertNull(target(SPIRIT_TREE, "C: Your house"));
		}
		reset(client);
		group(InterfaceID.Menu.LJ_LAYER1, row("<col=735a28>1</col>: Some other menu row"), row("<col=735a28>C</col>: Your house"));
		assertNull("not the spirit tree menu", target(SPIRIT_TREE, "C: Your house"));
	}
}
