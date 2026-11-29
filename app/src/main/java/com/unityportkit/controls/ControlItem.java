package com.unityportkit.controls;

import org.json.JSONException;
import org.json.JSONObject;

public final class ControlItem {
    public static final String BUTTON = "button";
    public static final String STICK = "stick";
    public static final String DRAG = "drag";

    public String id;
    public String label;
    public String type;
    public float x;
    public float y;
    public int sizeDp;

    public ControlItem(String id, String label, String type, float x, float y, int sizeDp) {
        this.id = id;
        this.label = label;
        this.type = type;
        this.x = clamp(x);
        this.y = clamp(y);
        this.sizeDp = Math.max(44, Math.min(180, sizeDp));
    }

    public JSONObject toJson() throws JSONException {
        JSONObject json = new JSONObject();
        json.put("id", id);
        json.put("label", label);
        json.put("type", type);
        json.put("x", x);
        json.put("y", y);
        json.put("sizeDp", sizeDp);
        return json;
    }

    public static ControlItem fromJson(JSONObject json) throws JSONException {
        return new ControlItem(
                json.optString("id", "control"),
                json.optString("label", "A"),
                json.optString("type", BUTTON),
                (float) json.optDouble("x", 0.8),
                (float) json.optDouble("y", 0.7),
                json.optInt("sizeDp", 64)
        );
    }

    private static float clamp(float value) {
        return Math.max(0.04f, Math.min(0.96f, value));
    }
}
