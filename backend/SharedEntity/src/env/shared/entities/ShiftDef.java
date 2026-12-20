package env.shared.entities;

/** فترة دوام (صباحي، مسائي، ليلي...) قابلة للتخصيص والإضافة. */
public class ShiftDef {
    private String id = "";
    private String name = "";
    private String startTime = "08:00";
    private String endTime = "16:00";
    private String color = "#1f8a4c";
    private boolean active = true;

    public ShiftDef() { }
    public ShiftDef(String id, String name, String startTime, String endTime, String color, boolean active) {
        this.id = id; this.name = name; this.startTime = startTime; this.endTime = endTime; this.color = color; this.active = active;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id == null ? "" : id.trim(); }
    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? "" : name.trim(); }
    public String getStartTime() { return startTime; }
    public void setStartTime(String startTime) { this.startTime = startTime == null ? "" : startTime.trim(); }
    public String getEndTime() { return endTime; }
    public void setEndTime(String endTime) { this.endTime = endTime == null ? "" : endTime.trim(); }
    public String getColor() { return color; }
    public void setColor(String color) { this.color = color == null || color.isBlank() ? "#6d191b" : color.trim(); }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
