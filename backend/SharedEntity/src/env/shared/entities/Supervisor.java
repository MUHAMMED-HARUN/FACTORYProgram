package env.shared.entities;

/** مشرف إنتاج أو مدقق كميات. */
public class Supervisor {
    private String id = "";
    private String name = "";
    private String role = "مشرف إنتاج";
    private String phone = "";
    private boolean active = true;

    public Supervisor() { }
    public Supervisor(String id, String name, String role, String phone, boolean active) {
        this.id = id; this.name = name; this.role = role; this.phone = phone; this.active = active;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id == null ? "" : id.trim(); }
    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? "" : name.trim(); }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role == null ? "" : role.trim(); }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone == null ? "" : phone.trim(); }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
