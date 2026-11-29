package com.unityportkit.controls;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public final class ControlProfile {
    public String name;
    public final List<ControlItem> controls = new ArrayList<>();

    public ControlProfile(String name) {
        this.name = name == null || name.trim().isEmpty() ? "Мой профиль" : name.trim();
    }

    public static ControlProfile createDefault() {
        ControlProfile profile = new ControlProfile("Универсальная раскладка");
        profile.controls.add(new ControlItem("move", "MOVE", ControlItem.STICK, 0.16f, 0.76f, 108));
        profile.controls.add(new ControlItem("camera", "LOOK", ControlItem.DRAG, 0.64f, 0.70f, 116));
        profile.controls.add(new ControlItem("action_a", "A", ControlItem.BUTTON, 0.84f, 0.76f, 66));
        profile.controls.add(new ControlItem("action_b", "B", ControlItem.BUTTON, 0.94f, 0.62f, 58));
        profile.controls.add(new ControlItem("menu", "≡", ControlItem.BUTTON, 0.94f, 0.12f, 48));
        return profile;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject json = new JSONObject();
        json.put("schemaVersion", 1);
        json.put("profileName", name);
        JSONArray items = new JSONArray();
        for (ControlItem item : controls) items.put(item.toJson());
        json.put("controls", items);
        return json;
    }

    public static ControlProfile fromJson(String source) throws JSONException {
        JSONObject json = new JSONObject(source);
        ControlProfile profile = new ControlProfile(json.optString("profileName", "Импортированный профиль"));
        JSONArray items = json.optJSONArray("controls");
        if (items == null) throw new JSONException("В файле нет массива controls");
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item != null) profile.controls.add(ControlItem.fromJson(item));
        }
        if (profile.controls.isEmpty()) throw new JSONException("В профиле нет элементов управления");
        return profile;
    }
}
