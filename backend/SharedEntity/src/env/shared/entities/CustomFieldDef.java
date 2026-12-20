package env.shared.entities;

import java.util.ArrayList;
import java.util.List;

/**
 * تعريف حقل مخصص ديناميكي يضاف من config.json أو من واجهة الإعدادات
 * دون الحاجة لتعديل الكود (text, number, select, boolean).
 */
public class CustomFieldDef {
    private String key = "";
    private String label = "";
    private String type = "text"; // text | number | select | boolean
    private boolean required;
    private List<String> options = new ArrayList<>();
    private String defaultValue = "";

    public CustomFieldDef() { }

    public CustomFieldDef(String key, String label, String type, boolean required, List<String> options, String defaultValue) {
        this.key = key;
        this.label = label;
        this.type = type;
        this.required = required;
        this.options = options == null ? new ArrayList<>() : new ArrayList<>(options);
        this.defaultValue = defaultValue == null ? "" : defaultValue;
    }

    public String getKey() { return key; }
    public void setKey(String key) { this.key = key == null ? "" : key.trim(); }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label == null ? "" : label.trim(); }
    public String getType() { return type; }
    public void setType(String type) { this.type = type == null || type.isBlank() ? "text" : type.trim(); }
    public boolean isRequired() { return required; }
    public void setRequired(boolean required) { this.required = required; }
    public List<String> getOptions() { return options; }
    public void setOptions(List<String> options) { this.options = options == null ? new ArrayList<>() : new ArrayList<>(options); }
    public String getDefaultValue() { return defaultValue; }
    public void setDefaultValue(String defaultValue) { this.defaultValue = defaultValue == null ? "" : defaultValue; }
}
