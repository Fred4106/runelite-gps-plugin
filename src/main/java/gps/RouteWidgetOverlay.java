package gps;

import java.awt.*;
import java.awt.*;
import java.awt.geom.*;
import net.runelite.api.*;
import net.runelite.api.widgets.*;
import net.runelite.client.ui.overlay.*;
import net.runelite.client.ui.overlay.*;

/**
 * Frames the spell the displayed route casts next in the open spellbook (see {@link SpellWidgets}),
 * in the "Next item" colour: Spellbook Swap instead while a spell of another book is to be cast
 * through it and that book is not the one showing. Nothing when the next step is not a spell or
 * its spellbook is not open. Otherwise, while the route's next method is picked in an open travel menu
 * (Master scroll book, fairy ring log, spirit tree; see {@link NetworkMenuRows}), frames that row. Nothing
 * is written into the menu and nothing is scrolled.
 */
final class RouteWidgetOverlay extends Overlay {
    private final Client client;
    private final ShortestPathPlugin plugin;

    RouteWidgetOverlay(Client client, ShortestPathPlugin plugin) {
        this.client = client;
        this.plugin = plugin;
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
        setPriority(PRIORITY_LOW);
    }

    @Override public Dimension render(Graphics2D graphics) {
        if (!plugin.display().highlightRouteItem) return null;
        RouteItemCue cue = plugin.nextStepItems();
        Widget target = null;
        if (cue != null && cue.spell != null) {
            int component = SpellWidgets.componentFor(cue.spell);
            target = component < 0 ? null : client.getWidget(component);
            if ((target == null || target.isHidden()) && cue.swap != null && cue.swap.startsWith("Spellbook Swap"))
                target = client.getWidget(SpellWidgets.componentFor("Spellbook Swap"));
        }
        else {
            RouteOption route = plugin.getDisplayedRoute();
            target = NetworkMenuRows.find(client, route == null ? null : route.nextMenuMethod(plugin.displayedRouteProgress()));
        }
        if (target != null && !target.isHidden()) frame(graphics, target, plugin.display().colourRouteItem);
        return null;
    }

    /**
     * Outlines the row, clipped to the menu layers around it so a row scrolled out of view draws nothing
     * outside the menu. A text row is widened 4 px each side: its drawn label and shortcut can reach past it.
     */
    static void frame(Graphics2D graphics, Widget target, Color colour) {
        Rectangle bounds = target.getBounds();
        Rectangle visible = new Rectangle(bounds);
        if (target.getType() == WidgetType.TEXT) visible.grow(4, 0);
        for (Widget parent = target.getParent(); parent != null; parent = parent.getParent())
            if (parent.getType() == WidgetType.LAYER) visible = visible.intersection(parent.getBounds());
        if (!visible.intersects(bounds)) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            // Fit the sides to the visible column. Vertically, let scrolled rows slide out of view.
            g.clip(visible);
            g.setColor(colour);
            g.setStroke(new BasicStroke(2));
            g.draw(new RoundRectangle2D.Double(visible.x + 1, bounds.y + 1, visible.width - 2, bounds.height - 2, 6, 6));
        }
        finally {
            g.dispose();
        }
    }
}
