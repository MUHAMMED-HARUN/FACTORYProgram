package env.shared.entities;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** إعدادات التطبيق القابلة للتخصيص بالكامل من config.json. */
public class AppConfig {
    private String appName = "نظام مراقبة إنتاج المصنع";
    private String subtitle = "تدقيق الإنتاج اليومي، الورديات، والإخراج إلى المستودعات";
    private String defaultUnit = "قطعة";
    private boolean requireInvoiceImageOnDispatch = false;
    private boolean allowDispatchExceedProduced = false;
    private int maxInvoiceSizeMb = 8;
    private Map<String, String> theme = new LinkedHashMap<>();
    private List<CustomFieldDef> customFields = new ArrayList<>();

    public String getAppName() { return appName; }
    public void setAppName(String appName) { this.appName = appName == null || appName.isBlank() ? "نظام مراقبة إنتاج المصنع" : appName.trim(); }
    public String getSubtitle() { return subtitle; }
    public void setSubtitle(String subtitle) { this.subtitle = subtitle == null ? "" : subtitle.trim(); }
    public String getDefaultUnit() { return defaultUnit; }
    public void setDefaultUnit(String defaultUnit) { this.defaultUnit = defaultUnit == null || defaultUnit.isBlank() ? "قطعة" : defaultUnit.trim(); }
    public boolean isRequireInvoiceImageOnDispatch() { return requireInvoiceImageOnDispatch; }
    public void setRequireInvoiceImageOnDispatch(boolean requireInvoiceImageOnDispatch) { this.requireInvoiceImageOnDispatch = requireInvoiceImageOnDispatch; }
    public boolean isAllowDispatchExceedProduced() { return allowDispatchExceedProduced; }
    public void setAllowDispatchExceedProduced(boolean allowDispatchExceedProduced) { this.allowDispatchExceedProduced = allowDispatchExceedProduced; }
    public int getMaxInvoiceSizeMb() { return maxInvoiceSizeMb; }
    public void setMaxInvoiceSizeMb(int maxInvoiceSizeMb) { this.maxInvoiceSizeMb = Math.max(1, Math.min(25, maxInvoiceSizeMb)); }
    public Map<String, String> getTheme() { return theme; }
    public void setTheme(Map<String, String> theme) { this.theme = theme == null ? new LinkedHashMap<>() : new LinkedHashMap<>(theme); }
    public List<CustomFieldDef> getCustomFields() { return customFields; }
    public void setCustomFields(List<CustomFieldDef> customFields) { this.customFields = customFields == null ? new ArrayList<>() : new ArrayList<>(customFields); }
}
