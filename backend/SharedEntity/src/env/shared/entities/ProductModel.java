package env.shared.entities;

/** موديل منتج في المصنع (مثل: DCL 43 دفاية). */
public class ProductModel {
    private String id = "";
    private String code = "";
    private String name = "";
    private String category = "";
    private String unit = "قطعة";
    private boolean active = true;

    public ProductModel() { }
    public ProductModel(String id, String code, String name, String category, String unit, boolean active) {
        this.id = id; this.code = code; this.name = name; this.category = category; this.unit = unit; this.active = active;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id == null ? "" : id.trim(); }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code == null ? "" : code.trim(); }
    public String getName() { return name; }
    public void setName(String name) { this.name = name == null ? "" : name.trim(); }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category == null ? "" : category.trim(); }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit == null || unit.isBlank() ? "قطعة" : unit.trim(); }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
