package gps;

import gps.transport.Transport;
import gps.transport.TransportLoader;
import java.awt.Font;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.runelite.client.ui.FontManager;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

/**
 * The sidebar and the HUD draw every string with RuneLite's bundled RuneScape fonts (see the
 * setFont calls in the views and RouteDirectionsOverlay.fontsFor), which carry a small glyph set:
 * a character outside it can show as an empty box. This checks the string literals in the
 * plugin's code, every travel method's labels and every destination name against those fonts.
 * <p>
 * Two glyphs are allowed although the fonts lack them: the done-step tick (U+2713) and the fairy
 * ring mushroom (U+1F344) render through the JVM's system-font fallback, verified in-game on
 * Windows (see the comments where RouteDirectionsOverlay and RouteDirections draw them).
 * <p>
 * Five more are in use today and drawn the same way: the sailing steps' boat (U+26F5), the
 * withdraw list's bullet (U+2022), the notice banners' dismiss cross (U+2715), the issue report's
 * menu glyph (U+22EF) and the en dash (U+2013) in one wiki destination name. They are listed
 * here, not replaced, because changing what the player sees is a decision of its own; a platform
 * without the fallback may show them as boxes. Anything new must draw in the bundled fonts.
 */
public class BundledFontGlyphsTest
{
	private static final String[] FACES = {"runescape.ttf", "runescape_small.ttf", "runescape_bold.ttf"};
	private static final Set<Integer> VERIFIED_FALLBACK = Set.of(0x2713, 0x1F344);
	private static final Set<Integer> IN_USE_UNDECIDED = Set.of(0x26F5, 0x2022, 0x2715, 0x22EF, 0x2013);

	@Test
	public void theCodesStringsDrawInTheBundledFonts() throws Exception
	{
		List<Font> fonts = fonts();
		List<String> problems = new ArrayList<>();
		List<Path> sources;
		try (Stream<Path> walk = Files.walk(Paths.get("src/main/java/gps")))
		{
			sources = walk.filter(p -> p.toString().endsWith(".java")).sorted().collect(Collectors.toList());
		}
		for (Path source : sources)
		{
			String code = new String(Files.readAllBytes(source), StandardCharsets.UTF_8);
			for (Literal literal : literals(code))
			{
				String missing = missing(fonts, literal.text);
				if (!missing.isEmpty())
				{
					problems.add(source.getFileName() + ":" + literal.line + " " + missing);
				}
			}
		}
		assertEquals("string literals the bundled fonts cannot draw", List.of(), problems);
	}

	@Test
	public void everyTravelMethodsLabelsDrawInTheBundledFonts() throws Exception
	{
		// Each glyph the fonts lack, with how many labels use it and the first two of them.
		List<Font> fonts = fonts();
		Map<String, List<String>> problems = new TreeMap<>();
		for (Set<Transport> transports : TransportLoader.loadAllFromResources().values())
		{
			for (Transport transport : transports)
			{
				if (transport.getDisplayInfo() == null)
				{
					continue;
				}
				TeleportMethod method = TeleportMethod.fromTransport(transport);
				for (String text : List.of(method.label(), method.routeLabel(), RouteDirections.methodText(method)))
				{
					String missing = missing(fonts, text);
					if (!missing.isEmpty())
					{
						problems.computeIfAbsent(missing, k -> new ArrayList<>()).add(text);
					}
				}
			}
		}
		Map<String, String> summary = new TreeMap<>();
		problems.forEach((glyphs, texts) -> summary.put(glyphs, texts.size() + " labels, e.g. " + texts.subList(0, Math.min(2, texts.size()))));
		assertEquals("method labels the bundled fonts cannot draw", Map.of(), summary);
	}

	@Test
	public void everyDestinationNameDrawsInTheBundledFonts() throws Exception
	{
		List<Font> fonts = fonts();
		Set<String> problems = new TreeSet<>();
		for (Destinations.Entry entry : Destinations.resourceEntries())
		{
			for (String text : List.of(entry.name, Destinations.categoryLabel(entry.category)))
			{
				String missing = missing(fonts, text);
				if (!missing.isEmpty())
				{
					problems.add(text + " " + missing);
				}
			}
		}
		assertEquals("destination names the bundled fonts cannot draw", Set.of(), problems);
	}

	private static List<Font> fonts() throws Exception
	{
		List<Font> fonts = new ArrayList<>();
		for (String face : FACES)
		{
			try (InputStream stream = FontManager.class.getResourceAsStream(face))
			{
				fonts.add(Font.createFont(Font.TRUETYPE_FONT, stream));
			}
		}
		return fonts;
	}

	/** The code points of {@code text} some bundled face cannot draw, as U+XXXX, outside the verified fallbacks. */
	private static String missing(List<Font> fonts, String text)
	{
		Set<String> missing = new TreeSet<>();
		text.codePoints().forEach(cp ->
		{
			if (VERIFIED_FALLBACK.contains(cp) || IN_USE_UNDECIDED.contains(cp))
			{
				return;
			}
			for (Font font : fonts)
			{
				if (!font.canDisplay(cp))
				{
					missing.add(String.format("U+%04X", cp));
				}
			}
		});
		return String.join(" ", missing);
	}

	private static final class Literal
	{
		final int line;
		final String text;

		Literal(int line, String text)
		{
			this.line = line;
			this.text = text;
		}
	}

	/**
	 * The string and char literals of a source file, escapes decoded, comments skipped. A literal
	 * that is only searched for in data (the first argument of indexOf or replace) is never drawn
	 * and is left out.
	 */
	private static List<Literal> literals(String code) throws IOException
	{
		List<Literal> literals = new ArrayList<>();
		int line = 1;
		int i = 0;
		while (i < code.length())
		{
			char c = code.charAt(i);
			if (c == '\n')
			{
				line++;
				i++;
			}
			else if (code.startsWith("//", i))
			{
				while (i < code.length() && code.charAt(i) != '\n')
				{
					i++;
				}
			}
			else if (code.startsWith("/*", i))
			{
				int end = code.indexOf("*/", i + 2);
				end = end < 0 ? code.length() : end + 2;
				line += (int) code.substring(i, end).chars().filter(ch -> ch == '\n').count();
				i = end;
			}
			else if (c == '"' || c == '\'')
			{
				int start = i;
				StringBuilder text = new StringBuilder();
				i++;
				while (i < code.length() && code.charAt(i) != c)
				{
					if (code.charAt(i) == '\\')
					{
						char next = code.charAt(i + 1);
						if (next == 'u')
						{
							text.append((char) Integer.parseInt(code.substring(i + 2, i + 6), 16));
							i += 6;
							continue;
						}
						text.append(next);
						i += 2;
						continue;
					}
					text.append(code.charAt(i++));
				}
				i++;
				String before = code.substring(Math.max(0, start - 9), start);
				if (!before.endsWith("indexOf(") && !before.endsWith("replace("))
				{
					literals.add(new Literal(line, text.toString()));
				}
			}
			else
			{
				i++;
			}
		}
		return literals;
	}
}
