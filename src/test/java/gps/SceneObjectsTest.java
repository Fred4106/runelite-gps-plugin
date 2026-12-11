package gps;

import net.runelite.api.Client;
import net.runelite.api.Scene;
import net.runelite.api.Tile;
import net.runelite.api.WallObject;
import net.runelite.api.WorldView;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A scene that is still loading can lack its tiles, one floor or one column of a floor. A door
 * check on such a tile cannot know whether the door stands there: it is unknown (out of scene),
 * never a crash on the client thread.
 */
public class SceneObjectsTest
{
	private static final int DOOR = 1530;
	private static final int TILE = WorldPointUtil.packWorldPoint(3210, 3210, 0);

	private final Client client = mock(Client.class);
	private final WorldView view = mock(WorldView.class);
	private final Scene scene = mock(Scene.class);

	public SceneObjectsTest()
	{
		when(client.getTopLevelWorldView()).thenReturn(view);
		when(view.getPlane()).thenReturn(0);
		when(view.getBaseX()).thenReturn(3200);
		when(view.getBaseY()).thenReturn(3200);
		when(view.getSizeX()).thenReturn(104);
		when(view.getSizeY()).thenReturn(104);
		when(view.getScene()).thenReturn(scene);
	}

	@Test
	public void aSceneWithoutTilesIsUnknown()
	{
		when(view.getScene()).thenReturn(null);
		assertEquals(SceneObjects.Presence.OUT_OF_SCENE, SceneObjects.presence(client, TILE, DOOR));
		when(view.getScene()).thenReturn(scene);
		when(scene.getTiles()).thenReturn(null);
		assertEquals(SceneObjects.Presence.OUT_OF_SCENE, SceneObjects.presence(client, TILE, DOOR));
	}

	@Test
	public void aMissingFloorOrColumnIsUnknown()
	{
		when(scene.getTiles()).thenReturn(new Tile[4][][]);
		assertEquals("a floor not loaded yet", SceneObjects.Presence.OUT_OF_SCENE, SceneObjects.presence(client, TILE, DOOR));
		when(scene.getTiles()).thenReturn(new Tile[4][104][]);
		assertEquals("a column not loaded yet", SceneObjects.Presence.OUT_OF_SCENE, SceneObjects.presence(client, TILE, DOOR));
	}

	@Test
	public void aLoadedTileStillAnswers()
	{
		Tile[][][] tiles = new Tile[4][104][104];
		Tile tile = mock(Tile.class);
		tiles[0][10][10] = tile;
		when(scene.getTiles()).thenReturn(tiles);
		assertEquals(SceneObjects.Presence.ABSENT, SceneObjects.presence(client, TILE, DOOR));
		WallObject door = mock(WallObject.class);
		when(door.getId()).thenReturn(DOOR);
		when(tile.getWallObject()).thenReturn(door);
		assertEquals(SceneObjects.Presence.PRESENT, SceneObjects.presence(client, TILE, DOOR));
	}
}
