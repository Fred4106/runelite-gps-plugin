package gps;

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import net.runelite.client.config.FontType;
import net.runelite.client.ui.FontManager;
import org.junit.Test;
import org.mockito.Mockito;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * The directions overlay's three fonts (current step, next step, the rest): the native RuneScape
 * faces by default, or a custom font from RuneLite's font editor on every line with the current
 * step still bold (feature request 2026-11-04; the size presets went with it to save hub tokens).
 */
public class OverlayFontsTest
{
	@Test
	public void theNativeFacesKeepTheirHierarchy()
	{
		Font[] fonts = RouteDirectionsOverlay.fontsFor(null);
		assertEquals(FontManager.getRunescapeBoldFont(), fonts[0]);
		assertEquals(FontManager.getRunescapeFont(), fonts[1]);
		assertEquals(FontManager.getRunescapeSmallFont(), fonts[2]);
	}

	@Test
	public void aCustomFontDrawsEveryLineWithTheCurrentStepBold()
	{
		Font[] fonts = RouteDirectionsOverlay.fontsFor(FontType.REGULAR.withFamily("Dialog").withSize(14));
		assertEquals("Dialog", fonts[0].getFamily());
		assertEquals(14, fonts[0].getSize());
		assertTrue("the current step keeps its bold weight", fonts[0].isBold());
		assertEquals(14, fonts[1].getSize());
		assertEquals(14, fonts[2].getSize());
	}

	/**
	 * A custom font may lack the ellipsis (U+2026) the overlay cuts long lines with: three dots
	 * then. The cut steps by code point, so it never leaves half of the fairy ring mushroom.
	 */
	@Test
	public void aLongLineIsCutWithAnEllipsisTheFontCanDraw()
	{
		Graphics2D graphics = Mockito.mock(Graphics2D.class);
		FontMetrics metrics = Mockito.mock(FontMetrics.class);
		Mockito.when(metrics.stringWidth(Mockito.anyString())).thenAnswer(i -> 5 * ((String) i.getArgument(0)).length());
		Font plain = Mockito.mock(Font.class);
		Font noEllipsis = Mockito.mock(Font.class);
		Mockito.when(plain.canDisplay('\u2026')).thenReturn(true);
		Mockito.when(graphics.getFontMetrics(Mockito.any(Font.class))).thenReturn(metrics);

		assertEquals("Use Rat\u2026", RouteDirectionsOverlay.ellipsize(graphics, plain, "Use Rat Pits", 40));
		assertEquals("Use R...", RouteDirectionsOverlay.ellipsize(graphics, noEllipsis, "Use Rat Pits", 40));
		assertEquals("Use Rat Pits", RouteDirectionsOverlay.ellipsize(graphics, noEllipsis, "Use Rat Pits", 60));

		String cut = RouteDirectionsOverlay.ellipsize(graphics, plain, "\uD83C\uDF44 Fairy ring to Zanaris", 12);
		assertTrue("no half of a surrogate pair: " + cut, cut.chars().noneMatch(c -> Character.isSurrogate((char) c)));
	}
}
