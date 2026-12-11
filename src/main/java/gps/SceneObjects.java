package gps;

import net.runelite.api.*;
import net.runelite.api.*;
import net.runelite.api.coords.*;

/**
 * Live-scene object queries shared by the overlays, mainly the "is this door still closed"
 * check: a door is closed exactly while its closed-variant object id stands on the tile, and
 * opening it swaps the object out, so presence is the whole test.
 */
public class SceneObjects {
    /**
     * Scene knowledge about an object id on a tile: standing there, verified absent (the tile is
     * loaded and the object isn't on it — for a door's closed variant that means it stands open),
     * or unknowable because the tile isn't in the loaded scene.
     */
    public enum Presence {
        PRESENT,
        ABSENT,
        OUT_OF_SCENE
    }

    /**
     * Whether an object with this id currently stands on the tile (wall objects cover doors;
     * gates and double doors can be game objects). Only tiles inside the loaded scene can
     * match — which is fine for hints, they matter when the player is close enough to see the
     * object.
     */
    public static boolean objectPresent(Client client, int packedLocation, int objectId) {
        return presence(client, packedLocation, objectId) == Presence.PRESENT;
    }

    public static Presence presence(Client client, int packedLocation, int objectId) {
        // A scene still loading can lack its tiles, a floor or a column of one: a tile there is
        // unknown, the same as one outside the scene.
        WorldView view = client.getTopLevelWorldView();
        Scene scene = view == null ? null : view.getScene();
        Tile[][][] tiles = scene == null ? null : scene.getTiles();
        if (tiles == null) return Presence.OUT_OF_SCENE;
        boolean inScene = false;
        PrimitiveIntList points = WorldPointUtil.toLocalInstance(client, packedLocation);
        for (int i = 0; i < points.size(); i++) {
            LocalPoint lp = WorldPointUtil.toLocalPoint(client, points.get(i));
            if (lp == null) continue;
            int plane = WorldPointUtil.unpackWorldPlane(points.get(i));
            if (plane < 0 || plane >= tiles.length || tiles[plane] == null) continue;
            int sceneX = lp.getSceneX();
            int sceneY = lp.getSceneY();
            if (sceneX < 0 || sceneY < 0 || sceneX >= tiles[plane].length || tiles[plane][sceneX] == null
                || sceneY >= tiles[plane][sceneX].length) continue;
            Tile tile = tiles[plane][sceneX][sceneY];
            if (tile == null) continue;
            inScene = true;
            WallObject wall = tile.getWallObject();
            if (wall != null && wall.getId() == objectId) return Presence.PRESENT;
            GameObject[] gameObjects = tile.getGameObjects();
            if (gameObjects != null) {
                for (var gameObject : gameObjects) {
                    if (gameObject != null && gameObject.getId() == objectId) return Presence.PRESENT;
                }
            }
        }
        return inScene ? Presence.ABSENT : Presence.OUT_OF_SCENE;
    }
}
