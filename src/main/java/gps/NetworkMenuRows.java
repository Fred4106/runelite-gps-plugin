package gps;

import net.runelite.api.*;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.gameval.InterfaceID.*;
import net.runelite.api.widgets.*;

/**
 * The row of an open travel menu that a method picks, matched on the label the menu draws: the Master scroll
 * book entry, the fairy ring code (favourites, then the log) or the spirit tree destination. The overlay asks
 * every frame: nothing is allocated until the menu is open, and the rows are compared in place.
 */
final class NetworkMenuRows {
    private static final String SCROLL_BOOK = "Master scroll book: ";

    static Widget find(Client client, TeleportMethod method) {
        String name = method == null ? null : method.getDisplayInfo();
        if (name == null) return null;
        switch (method.getType()) {
            case TELEPORTATION_ITEM:
                Widget book = open(client, Bookofscrolls.CONTENTS);
                // "Master scroll book: Key master teleport" is the entry named "<col=ff981f>Key Master teleport scroll".
                return book == null || !name.startsWith(SCROLL_BOOK) ? null
                    : row(book.getStaticChildren(), name.substring(SCROLL_BOOK.length()) + " scroll", true, false);
            case FAIRY_RING:
                Widget faves = open(client, FairyringsLog.FAVES), log = open(client, FairyringsLog.CONTENTS);
                Widget fave = faves == null ? null : row(faves.getStaticChildren(), name, false, false);
                return fave != null || log == null ? fave : row(log.getDynamicChildren(), name, false, false);
            case SPIRIT_TREE:
                Widget menu = open(client, InterfaceID.Menu.LJ_LAYER1);
                if (menu == null) menu = open(client, MenuNew.TEXT);
                Widget[] rows = menu == null ? null : menu.getDynamicChildren();
                // The same menus serve other choices; SpiritTreeSync's first-row test tells this one. "C: Your house"
                // is drawn "<col=..>C</col>: Your house (Rimmington)"; a greyed tree's name is in another colour tag.
                return rows == null || rows.length == 0 || rows[0] == null || rows[0].getText() == null
                    || rows[0].getText().length() != SpiritTreeSync.FIRST_ROW_LENGTH ? null
                    : row(rows, name.substring(Math.max(0, name.indexOf(':'))), false, true);
            default:
                return null;
        }
    }

    private static Widget open(Client client, int component) {
        Widget widget = client.getWidget(component);
        return widget == null || widget.isHidden() ? null : widget;
    }

    /** The shown row whose text (or name) after its last tag is {@code label}, or label + " (..." if {@code suffix}. */
    private static Widget row(Widget[] rows, String label, boolean byName, boolean suffix) {
        if (rows == null) return null;
        for (Widget row : rows) {
            String text = row == null || row.isHidden() ? null : byName ? row.getName() : row.getText();
            if (text == null) continue;
            int start = text.lastIndexOf('>') + 1, end = start + label.length();
            if (text.regionMatches(true, start, label, 0, label.length()) && (end == text.length() || suffix && text.startsWith(" (", end)))
                return row;
        }
        return null;
    }
}
