package env.shared.entities;

/** مستودع يستقبل الكميات المخرجة من المصنع. */
public class Warehouse {
    private String id = "";
    private String name = "";
    private String location = "";
    private String keeper = "";
    private boolean active = true;

    public Warehouse() { }
    public Warehouse(String id, String name, String location, String keeper, boolean active) {
        this.id = id; this.name = name; this.location = location; this.keeper = keeper; this.active = active;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id == null ? "" : id.trim(); }
    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? "" : name.trim(); }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location == null ? "" : location.trim(); }
    public String getKeeper() { return keeper; }
    public void setKeeper(String keeper) { this.keeper = keeper == null ? "" : keeper.trim(); }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
