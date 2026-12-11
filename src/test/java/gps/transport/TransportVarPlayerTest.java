package gps.transport;

import java.util.HashMap;
import java.util.Map;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;
import gps.transport.parser.VarCheckType;
import gps.transport.parser.VarRequirement;

public class TransportVarPlayerTest
{

	@Test
	public void testEqual()
	{
		Map<Integer, Integer> values = new HashMap<>();
		values.put(1, 5);
		VarRequirement v = VarRequirement.varPlayer(1, 5, VarCheckType.EQUAL);
		assertTrue(v.check(values));
		values.put(1, 4);
		assertFalse(v.check(values));
	}

	@Test
	public void testGreater()
	{
		Map<Integer, Integer> values = new HashMap<>();
		values.put(2, 10);
		VarRequirement v = VarRequirement.varPlayer(2, 5, VarCheckType.GREATER);
		assertTrue(v.check(values));
		values.put(2, 5);
		assertFalse(v.check(values));
	}

	@Test
	public void testSmaller()
	{
		Map<Integer, Integer> values = new HashMap<>();
		values.put(3, 3);
		VarRequirement v = VarRequirement.varPlayer(3, 5, VarCheckType.SMALLER);
		assertTrue(v.check(values));
		values.put(3, 5);
		assertFalse(v.check(values));
	}

	@Test
	public void testBitSet()
	{
		Map<Integer, Integer> values = new HashMap<>();
		values.put(4, 0b1010);
		VarRequirement v = VarRequirement.varPlayer(4, 0b0010, VarCheckType.BIT_SET);
		assertTrue(v.check(values));
		v = VarRequirement.varPlayer(4, 0b0100, VarCheckType.BIT_SET);
		assertFalse(v.check(values));
	}

	@Test
	public void testCooldownMinutes()
	{
		Map<Integer, Integer> values = new HashMap<>();
		long nowMinutes = System.currentTimeMillis() / 60000;
		values.put(5, (int) (nowMinutes - 10));

		VarRequirement v = VarRequirement.varPlayer(5, 5, VarCheckType.COOLDOWN_MINUTES);
		assertTrue(v.check(values));

		values.put(5, (int) (nowMinutes - 3));
		assertFalse(v.check(values));
	}

	/**
	 * The home teleport (892@30) and minigame teleport (888@20) var players hold the epoch minute
	 * of the last cast. RuneLite's Timers and Buffs plugin ends the timer at that minute's start
	 * plus the full cooldown, so once the whole 30 (or 20) minutes have passed the teleport is
	 * ready, not one minute later.
	 */
	@Test
	public void aCooldownIsOverOnceTheFullTimeHasPassed()
	{
		VarRequirement home = VarRequirement.varPlayer(892, 30, VarCheckType.COOLDOWN_MINUTES);
		VarRequirement minigame = VarRequirement.varPlayer(888, 20, VarCheckType.COOLDOWN_MINUTES);
		Map<Integer, Integer> values = new HashMap<>();
		long nowMinutes;
		boolean homeReady;
		boolean minigameReady;
		boolean homeOneShort;
		boolean minigameOneShort;
		do
		{
			// Repeat if the wall-clock minute turned over mid-check, so every case sees one "now".
			nowMinutes = System.currentTimeMillis() / 60000;
			values.put(892, (int) (nowMinutes - 30));
			values.put(888, (int) (nowMinutes - 20));
			homeReady = home.check(values);
			minigameReady = minigame.check(values);
			values.put(892, (int) (nowMinutes - 29));
			values.put(888, (int) (nowMinutes - 19));
			homeOneShort = home.check(values);
			minigameOneShort = minigame.check(values);
		}
		while (System.currentTimeMillis() / 60000 != nowMinutes);

		assertTrue("the home teleport is ready 30 minutes after the last cast", homeReady);
		assertTrue("the minigame teleport is ready 20 minutes after the last cast", minigameReady);
		assertFalse("the home teleport still cools down at 29 minutes", homeOneShort);
		assertFalse("the minigame teleport still cools down at 19 minutes", minigameOneShort);
	}
}
