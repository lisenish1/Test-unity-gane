package com.unityportkit.controls;

import org.junit.Test;
import static org.junit.Assert.*;

public class ControlProfileTest {
    @Test public void defaultProfileContainsUsefulStarterControls() {
        ControlProfile profile = ControlProfile.createDefault();
        assertEquals(5, profile.controls.size());
        assertEquals(ControlItem.STICK, profile.controls.get(0).type);
        assertEquals(ControlItem.DRAG, profile.controls.get(1).type);
    }

    @Test public void profileRoundTripPreservesNameAndControls() throws Exception {
        ControlProfile source = ControlProfile.createDefault();
        source.name = "Adventure layout";
        source.controls.get(2).label = "JUMP";

        ControlProfile restored = ControlProfile.fromJson(source.toJson().toString());

        assertEquals("Adventure layout", restored.name);
        assertEquals(source.controls.size(), restored.controls.size());
        assertEquals("JUMP", restored.controls.get(2).label);
        assertEquals(source.controls.get(2).x, restored.controls.get(2).x, 0.0001f);
    }

    @Test public void importedCoordinatesAndSizesAreBounded() throws Exception {
        String json = "{\"schemaVersion\":1,\"profileName\":\"test\",\"controls\":["
                + "{\"id\":\"x\",\"label\":\"A\",\"type\":\"button\",\"x\":5,\"y\":-2,\"sizeDp\":900}]}";
        ControlProfile profile = ControlProfile.fromJson(json);
        ControlItem item = profile.controls.get(0);

        assertEquals(0.96f, item.x, 0.0001f);
        assertEquals(0.04f, item.y, 0.0001f);
        assertEquals(180, item.sizeDp);
    }
}
