import com.impactvalley.mobile.GraphicsSettings;

public final class GraphicsSettingsTest {
    public static void main(String[] args) {
        GraphicsSettings s = new GraphicsSettings(GraphicsSettings.HIGH);
        assertEq(GraphicsSettings.HIGH, s.matchingPreset(), "default HIGH preset");
        assertTrue(!s.isCustom(), "HIGH preset is not custom");

        // Independent view distance ULTRA should mark settings as custom
        s.setViewDistance(GraphicsSettings.ULTRA);
        assertEq(GraphicsSettings.CUSTOM, s.matchingPreset(), "ULTRA view distance is custom");
        assertTrue(s.isCustom(), "isCustom when viewDistance=ULTRA");
        assertEq(GraphicsSettings.HIGH, s.terrainDetail, "terrainDetail unchanged");
        assertEq(GraphicsSettings.HIGH, s.worldScenery, "worldScenery unchanged");
        assertEq(GraphicsSettings.HIGH, s.skyAndWeather, "skyAndWeather unchanged");

        // View distance scaling should be strictly increasing from LOW -> MEDIUM -> HIGH -> ULTRA
        float prevFar = 0f;
        float prevFog = 0f;
        int prevRadius = 0;
        for (int level = GraphicsSettings.LOW; level <= GraphicsSettings.ULTRA; level++) {
            s.setViewDistance(level);
            assertTrue(s.farClipDistance() > prevFar, "farClip strictly increases at level " + level);
            assertTrue(s.baseFogDistance() > prevFog, "baseFog strictly increases at level " + level);
            assertTrue(s.terrainTileRadius() > prevRadius, "terrainTileRadius strictly increases at level " + level);
            assertTrue(s.farClipDistance() > s.baseFogDistance(), "farClip > baseFog at level " + level);
            prevFar = s.farClipDistance();
            prevFog = s.baseFogDistance();
            prevRadius = s.terrainTileRadius();
        }

        // Applying a preset resets all independent fields
        s.applyPreset(GraphicsSettings.LOW);
        assertEq(GraphicsSettings.LOW, s.matchingPreset(), "preset LOW matches");
        assertEq(GraphicsSettings.LOW, s.viewDistance, "viewDistance reset to LOW");
        assertEq(GraphicsSettings.LOW, s.terrainDetail, "terrainDetail reset to LOW");
        assertEq(GraphicsSettings.LOW, s.worldScenery, "worldScenery reset to LOW");
        assertEq(GraphicsSettings.LOW, s.skyAndWeather, "skyAndWeather reset to LOW");

        System.out.println("GraphicsSettingsTest passed.");
    }

    private static void assertEq(int expected, int actual, String message) {
        if (expected != actual) {
            throw new AssertionError(message + ": expected=" + expected + " actual=" + actual);
        }
    }

    private static void assertTrue(boolean cond, String message) {
        if (!cond) {
            throw new AssertionError(message);
        }
    }
}
