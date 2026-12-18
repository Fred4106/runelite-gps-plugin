package gps;

import gps.pathfinder.PathStep;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Set;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;
import org.junit.Test;

import static gps.transport.TransportType.FAIRY_RING;
import static gps.transport.TransportType.TELEPORTATION_ITEM;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The open travel menu row for the route's next method is outlined; nothing is written into the menu or scrolled. */
public class RouteWidgetOverlayTest
{
	private final Client client = mock(Client.class);
	private final ShortestPathPlugin plugin = mock(ShortestPathPlugin.class);
	private final RouteWidgetOverlay overlay = new RouteWidgetOverlay(client, plugin);
	private final TeleportMethod book = new TeleportMethod(TELEPORTATION_ITEM, "Master scroll book: Watson teleport", 2);
	private final TeleportMethod ring = new TeleportMethod(FAIRY_RING, "C K S", 3);
	private final List<PathStep> path = List.of(new PathStep(1, false), new PathStep(2, false), new PathStep(3, false));

	@Test
	public void movingToTheNextMethodMovesTheFrameAndClearingTheRouteRemovesIt()
	{
		var config = new ShortestPathConfig() { };
		when(plugin.display()).thenReturn(OverlaySettings.from(config));
		Widget contents = mock(Widget.class);
		when(client.getWidget(InterfaceID.Bookofscrolls.CONTENTS)).thenReturn(contents);
		Widget entry = mock(Widget.class);
		when(contents.getStaticChildren()).thenReturn(new Widget[]{entry});
		when(entry.getName()).thenReturn("Watson teleport scroll");
		when(entry.getBounds()).thenReturn(new Rectangle(8, 8, 25, 13));
		Widget log = mock(Widget.class);
		Widget code = mock(Widget.class);
		when(client.getWidget(InterfaceID.FairyringsLog.CONTENTS)).thenReturn(log);
		when(log.getDynamicChildren()).thenReturn(new Widget[]{code});
		when(code.getText()).thenReturn("C K S");
		when(code.getBounds()).thenReturn(new Rectangle(40, 40, 25, 13));
		var route = new RouteOption(path, List.of(book, ring), List.of(1, 2), List.of(3, 3),
			12, 12, true, Set.of(), List.of(0, 0), 0);
		when(plugin.getDisplayedRoute()).thenReturn(route);
		int colour = config.colourRouteItem().getRGB();
		assertEquals(colour, render().getRGB(18, 9));
		assertEquals(0, render().getRGB(50, 41));
		when(plugin.displayedRouteProgress()).thenReturn(1);
		assertEquals(0, render().getRGB(18, 9));
		assertEquals(colour, render().getRGB(50, 41));
		when(plugin.getDisplayedRoute()).thenReturn(null);
		assertEquals(0, render().getRGB(50, 41));
		when(plugin.getDisplayedRoute()).thenReturn(route);
		when(plugin.display()).thenReturn(OverlaySettings.from(new ShortestPathConfig()
		{
			@Override
			public boolean highlightRouteItem()
			{
				return false;
			}
		}));
		assertEquals(0, render().getRGB(50, 41));
		verify(code, never()).setText(anyString());
		verify(code, never()).setTextColor(anyInt());
		verify(log, never()).setScrollY(anyInt());
	}

	@Test
	public void aBankPickupAndTheTurnaroundHoldBackTheirLaterTeleports()
	{
		var bankPath = List.of(new PathStep(1, false), new PathStep(2, true), new PathStep(3, true));
		var bank = new RouteOption(bankPath, List.of(book), List.of(2), List.of(3),
			6, 6, true, Set.of(book), List.of(1), 0);
		assertNull("the book is still in the bank", bank.nextMenuMethod(0));
		assertSame(book, bank.nextMenuMethod(1));
		assertNull(bank.nextMenuMethod(2));
		var loop = new RouteOption(path, List.of(ring), List.of(2), List.of(3),
			6, 6, true, Set.of(), List.of(1), 0, 1);
		assertNull("the way back", loop.nextMenuMethod(0));
		assertSame(ring, loop.nextMenuMethod(1));
	}

	@Test
	public void aScrolledRowIsClippedToItsMenuAndATextRowFitsItsLabel()
	{
		var image = new BufferedImage(80, 80, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		Widget row = mock(Widget.class);
		Widget viewport = mock(Widget.class);
		when(row.getParent()).thenReturn(viewport);
		when(viewport.getType()).thenReturn(WidgetType.LAYER);
		when(viewport.getBounds()).thenReturn(new Rectangle(10, 20, 60, 40));
		when(row.getBounds()).thenReturn(new Rectangle(15, 13, 40, 15));
		RouteWidgetOverlay.frame(graphics, row, Color.YELLOW);
		assertEquals("above the menu", 0, image.getRGB(30, 14));
		assertEquals(Color.YELLOW.getRGB(), image.getRGB(30, 26));
		when(row.getBounds()).thenReturn(new Rectangle(15, 64, 40, 12));
		RouteWidgetOverlay.frame(graphics, row, Color.YELLOW);
		assertEquals("below the menu", 0, image.getRGB(30, 65));

		// A text row's label can reach past its widget (a shortcut prefix): widened 4 px each side, within the menu.
		Widget label = mock(Widget.class);
		when(label.getParent()).thenReturn(viewport);
		when(label.getType()).thenReturn(WidgetType.TEXT);
		when(label.getBounds()).thenReturn(new Rectangle(20, 30, 30, 12));
		RouteWidgetOverlay.frame(graphics, label, Color.RED);
		assertEquals(Color.RED.getRGB(), image.getRGB(17, 36));
		assertEquals(Color.RED.getRGB(), image.getRGB(52, 36));
		graphics.dispose();
	}

	private BufferedImage render()
	{
		var image = new BufferedImage(80, 80, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		overlay.render(graphics);
		graphics.dispose();
		return image;
	}
}
