package gps;

import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.events.ProfileChanged;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The routes mode is a RuneLite-profile setting, read once at startup. Switching profile swaps
 * the whole config underneath the plugin, so the mode must follow the newly active profile's
 * saved choice (the default when it has none), exactly as a startup on that profile would; and
 * the switch saves nothing, or the previous profile's mode would be written over the new one's.
 */
@RunWith(MockitoJUnitRunner.class)
public class RoutesModeProfileSwitchTest
{
	@Mock
	ConfigManager configManager;
	@Mock
	ClientThread clientThread;
	@InjectMocks
	ShortestPathPlugin plugin;

	@Test
	public void aProfileSwitchMakesTheModeFollowTheNewProfilesSavedChoice()
	{
		// RuneLite posts the event off the client thread; the plugin hops over (run inline here).
		lenient().doAnswer(i ->
		{
			((Runnable) i.getArgument(0)).run();
			return null;
		}).when(clientThread).invoke(any(Runnable.class));
		when(configManager.getConfiguration(ShortestPathPlugin.CONFIG_GROUP, ChoiceStore.CONFIG_KEY_MODE))
			.thenReturn("ALL_EVERYTHING", "OWNED_WITH_BANK", null);
		EventBus events = new EventBus();
		events.register(plugin);

		events.post(new ProfileChanged());
		assertEquals(AlternativeRoutesMode.ALL_EVERYTHING, plugin.getRoutesMode());
		events.post(new ProfileChanged());
		assertEquals(AlternativeRoutesMode.OWNED_WITH_BANK, plugin.getRoutesMode());
		events.post(new ProfileChanged());
		assertEquals("a profile with no saved mode gets the default", AlternativeRoutesMode.OWNED_INVENTORY,
			plugin.getRoutesMode());
		verify(configManager, never()).setConfiguration(anyString(), anyString(), anyString());
	}
}
