package gps;

import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.JComponent;
import org.junit.Test;
import org.mockito.Mockito;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.verify;

/**
 * Panel series P4: the route list's text rules, out of the panel class. A duration reads as
 * seconds under a minute and minutes plus seconds above; the busy note switches to "longer
 * routes" once the found routes span more than three times the cheapest (so the good ones are
 * in); an empty list is never in that state. A card click hands over the card's own route.
 */
public class RouteListViewTest
{
	private static RouteOption costing(int cost)
	{
		return new RouteOption(List.of(), List.of(), List.of(), List.of(), cost, cost, true, Set.of(), List.of(), 0);
	}

	@Test
	public void durationsReadAsSecondsThenMinutes()
	{
		assertEquals("0s", RouteListView.formatDuration(0));
		assertEquals("59s", RouteListView.formatDuration(59));
		assertEquals("1m 0s", RouteListView.formatDuration(60));
		assertEquals("2m 5s", RouteListView.formatDuration(125));
	}

	/**
	 * The click carries the route the card shows, not its rank: the page re-sorts while routes
	 * stream in, so a rank read when the click lands can name another route.
	 */
	@Test
	public void aCardClickHandsOverTheRouteItShows()
	{
		ShortestPathPlugin plugin = Mockito.mock(ShortestPathPlugin.class);
		RouteListView view = new RouteListView(plugin, RouteListViewTest::noMenu);
		RouteOption fast = costing(100);
		RouteOption slow = costing(200);
		view.show(List.of(fast, slow), null, false, true, Map.of());

		List<JComponent> cards = new ArrayList<>();
		collectCards(view, cards);
		assertEquals(2, cards.size());
		JComponent second = cards.get(1);
		second.dispatchEvent(new MouseEvent(second, MouseEvent.MOUSE_CLICKED, 0L, 0, 5, 5, 1, false));
		verify(plugin).selectRoute(slow);
	}

	/** The route cards in render order: the panels whose tooltip says what a click does. */
	private static void collectCards(Container parent, List<JComponent> cards)
	{
		for (Component child : parent.getComponents())
		{
			if (child instanceof JComponent && "Click to show this route on the map".equals(((JComponent) child).getToolTipText()))
			{
				cards.add((JComponent) child);
			}
			else if (child instanceof Container)
			{
				collectCards((Container) child, cards);
			}
		}
	}

	/** The priority menu is not under test (checkstyle wants a block's braces on their own lines). */
	private static void noMenu(Component component, TeleportMethod method)
	{
	}

	@Test
	public void theBusyNoteSaysLongerRoutesOnceTheSpreadPassesTheMultiple()
	{
		assertFalse(RouteListView.searchingLongerRoutes(List.of()));
		assertFalse(RouteListView.searchingLongerRoutes(List.of(costing(100))));
		assertFalse("three times exactly is not past the multiple",
			RouteListView.searchingLongerRoutes(List.of(costing(100), costing(300))));
		assertTrue(RouteListView.searchingLongerRoutes(List.of(costing(100), costing(200), costing(301))));
	}
}
