package gps.transport;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.runelite.api.gameval.VarbitID;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;
import gps.transport.parser.VarRequirement;

/**
 * The master scroll book keeps its Watson teleport scroll count split over two varbits,
 * BOOKOFSCROLLS_WATSON_LOWBITS (8253) and BOOKOFSCROLLS_WATSON_HIGHBITS (8252). A count whose
 * low bits are all zero (a whole multiple of the low varbit's range) still means scrolls are
 * stored, so the row must unlock when either half is non-zero.
 */
public class ScrollBookWatsonTest
{
	@Test
	public void aCountHeldOnlyInTheHighBitsUnlocksTheWatsonTeleport()
	{
		Transport watson = null;
		for (Set<Transport> transports : TransportLoader.loadAllFromResources().values())
		{
			for (Transport transport : transports)
			{
				if ("Master scroll book: Watson teleport".equals(transport.getDisplayInfo()))
				{
					watson = transport;
				}
			}
		}
		assertNotNull("the Watson scroll book row must load", watson);

		Map<Integer, Integer> highOnly = new HashMap<>();
		highOnly.put(VarbitID.BOOKOFSCROLLS_WATSON_LOWBITS, 0);
		highOnly.put(VarbitID.BOOKOFSCROLLS_WATSON_HIGHBITS, 1);
		assertTrue("scrolls counted only in the high bits must unlock the row", passes(watson, highOnly));

		Map<Integer, Integer> lowOnly = new HashMap<>();
		lowOnly.put(VarbitID.BOOKOFSCROLLS_WATSON_LOWBITS, 3);
		lowOnly.put(VarbitID.BOOKOFSCROLLS_WATSON_HIGHBITS, 0);
		assertTrue("scrolls counted in the low bits must unlock the row", passes(watson, lowOnly));

		Map<Integer, Integer> empty = new HashMap<>();
		empty.put(VarbitID.BOOKOFSCROLLS_WATSON_LOWBITS, 0);
		empty.put(VarbitID.BOOKOFSCROLLS_WATSON_HIGHBITS, 0);
		assertFalse("an empty Watson slot must keep the row locked", passes(watson, empty));
	}

	private static boolean passes(Transport transport, Map<Integer, Integer> values)
	{
		for (VarRequirement requirement : transport.getVarbits())
		{
			if (!requirement.check(values))
			{
				return false;
			}
		}
		return true;
	}
}
