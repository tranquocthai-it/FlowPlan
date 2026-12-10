package com.flowplan.schedule.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Thực thể đại diện cho một Bộ lịch trong danh sách "Bộ lịch của tôi".
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class UserCalendar {

    private String id;
    private String name;
    private String color;
    private boolean visible = true;

    @JsonProperty("isDefault")
    private boolean defaultCalendar = false;

    public UserCalendar() {}

    public UserCalendar(String id, String name, String color, boolean visible, boolean defaultCalendar) {
        this.id = id;
        this.name = name;
        this.color = color;
        this.visible = visible;
        this.defaultCalendar = defaultCalendar;
    }

    public UserCalendar copy() {
        return new UserCalendar(id, name, color, visible, defaultCalendar);
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public boolean isVisible() {
        return visible;
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    @JsonProperty("isDefault")
    public boolean isDefaultCalendar() {
        return defaultCalendar;
    }

    @JsonProperty("isDefault")
    public void setDefaultCalendar(boolean defaultCalendar) {
        this.defaultCalendar = defaultCalendar;
    }
}
