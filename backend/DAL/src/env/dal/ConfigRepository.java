package env.dal;

import env.shared.entities.AppConfig;
import env.shared.entities.CustomFieldDef;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ConfigRepository {
    private final DataPaths paths;

    public ConfigRepository(DataPaths paths) {
        this.paths = paths;
    }

    public synchronized AppConfig load() {
        if (!Files.exists(paths.configFile())) {
            AppConfig def = new AppConfig();
            save(def);
            return def;
        }
        Map<String, Object> m = Json.map(FileIO.readJson(paths.configFile()));
        AppConfig cfg = new AppConfig();
        cfg.setAppName(Json.str(m, "appName", cfg.getAppName()));
        cfg.setSubtitle(Json.str(m, "subtitle", cfg.getSubtitle()));
        cfg.setDefaultUnit(Json.str(m, "defaultUnit", cfg.getDefaultUnit()));
        cfg.setRequireInvoiceImageOnDispatch(Json.bool(m, "requireInvoiceImageOnDispatch", false));
        cfg.setAllowDispatchExceedProduced(Json.bool(m, "allowDispatchExceedProduced", false));
        cfg.setMaxInvoiceSizeMb(Json.integer(m, "maxInvoiceSizeMb", 8));

        Map<String, String> theme = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : Json.map(m.get("theme")).entrySet()) {
            theme.put(e.getKey(), e.getValue() == null ? "" : String.valueOf(e.getValue()));
        }
        cfg.setTheme(theme);

        List<CustomFieldDef> fields = new ArrayList<>();
        for (Object item : Json.list(m.get("customFields"))) {
            Map<String, Object> fm = Json.map(item);
            List<String> opts = new ArrayList<>();
            for (Object o : Json.list(fm.get("options"))) {
                if (o != null && !String.valueOf(o).isBlank()) opts.add(String.valueOf(o).trim());
            }
            fields.add(new CustomFieldDef(
                Json.str(fm, "key", ""),
                Json.str(fm, "label", ""),
                Json.str(fm, "type", "text"),
                Json.bool(fm, "required", false),
                opts,
                Json.str(fm, "defaultValue", "")
            ));
        }
        cfg.setCustomFields(fields);
        return cfg;
    }

    public synchronized void save(AppConfig cfg) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("appName", cfg.getAppName());
        m.put("subtitle", cfg.getSubtitle());
        m.put("defaultUnit", cfg.getDefaultUnit());
        m.put("requireInvoiceImageOnDispatch", cfg.isRequireInvoiceImageOnDispatch());
        m.put("allowDispatchExceedProduced", cfg.isAllowDispatchExceedProduced());
        m.put("maxInvoiceSizeMb", cfg.getMaxInvoiceSizeMb());
        m.put("theme", cfg.getTheme());
        List<Map<String, Object>> fl = new ArrayList<>();
        for (CustomFieldDef f : cfg.getCustomFields()) {
            Map<String, Object> fm = new LinkedHashMap<>();
            fm.put("key", f.getKey());
            fm.put("label", f.getLabel());
            fm.put("type", f.getType());
            fm.put("required", f.isRequired());
            fm.put("options", f.getOptions());
            fm.put("defaultValue", f.getDefaultValue());
            fl.add(fm);
        }
        m.put("customFields", fl);
        FileIO.writeJson(paths.configFile(), m);
    }
}
