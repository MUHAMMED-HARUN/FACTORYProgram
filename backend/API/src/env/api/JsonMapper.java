package env.api;

import env.dal.Json;
import env.shared.entities.AppConfig;
import env.shared.entities.AuditSummary;
import env.shared.entities.CustomFieldDef;
import env.shared.entities.DispatchInvoice;
import env.shared.entities.ProductModel;
import env.shared.entities.ProductionAudit;
import env.shared.entities.ShiftDef;
import env.shared.entities.Supervisor;
import env.shared.entities.Warehouse;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class JsonMapper {
    private JsonMapper() { }

    static Map<String, Object> toMap(AppConfig c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("appName", c.getAppName());
        m.put("subtitle", c.getSubtitle());
        m.put("defaultUnit", c.getDefaultUnit());
        m.put("requireInvoiceImageOnDispatch", c.isRequireInvoiceImageOnDispatch());
        m.put("allowDispatchExceedProduced", c.isAllowDispatchExceedProduced());
        m.put("maxInvoiceSizeMb", c.getMaxInvoiceSizeMb());
        m.put("theme", c.getTheme());
        List<Map<String, Object>> cfs = new ArrayList<>();
        for (CustomFieldDef f : c.getCustomFields()) {
            Map<String, Object> fm = new LinkedHashMap<>();
            fm.put("key", f.getKey());
            fm.put("label", f.getLabel());
            fm.put("type", f.getType());
            fm.put("required", f.isRequired());
            fm.put("options", f.getOptions());
            fm.put("defaultValue", f.getDefaultValue());
            cfs.add(fm);
        }
        m.put("customFields", cfs);
        return m;
    }

    static AppConfig fromConfigMap(Map<String, Object> m) {
        AppConfig c = new AppConfig();
        c.setAppName(Json.str(m, "appName", c.getAppName()));
        c.setSubtitle(Json.str(m, "subtitle", c.getSubtitle()));
        c.setDefaultUnit(Json.str(m, "defaultUnit", c.getDefaultUnit()));
        c.setRequireInvoiceImageOnDispatch(Json.bool(m, "requireInvoiceImageOnDispatch", false));
        c.setAllowDispatchExceedProduced(Json.bool(m, "allowDispatchExceedProduced", false));
        c.setMaxInvoiceSizeMb(Json.integer(m, "maxInvoiceSizeMb", 8));
        Map<String, String> theme = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : Json.map(m.get("theme")).entrySet()) {
            theme.put(e.getKey(), e.getValue() == null ? "" : String.valueOf(e.getValue()));
        }
        c.setTheme(theme);
        List<CustomFieldDef> cfs = new ArrayList<>();
        for (Object o : Json.list(m.get("customFields"))) {
            Map<String, Object> fm = Json.map(o);
            List<String> opts = new ArrayList<>();
            for (Object opt : Json.list(fm.get("options"))) {
                if (opt != null && !String.valueOf(opt).isBlank()) opts.add(String.valueOf(opt).trim());
            }
            cfs.add(new CustomFieldDef(
                Json.str(fm, "key", ""),
                Json.str(fm, "label", ""),
                Json.str(fm, "type", "text"),
                Json.bool(fm, "required", false),
                opts,
                Json.str(fm, "defaultValue", "")
            ));
        }
        c.setCustomFields(cfs);
        return c;
    }

    static Map<String, Object> toMap(Supervisor s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId()); m.put("name", s.getName()); m.put("role", s.getRole());
        m.put("phone", s.getPhone()); m.put("active", s.isActive());
        return m;
    }

    static Supervisor fromSupervisorMap(Map<String, Object> m) {
        return new Supervisor(Json.str(m, "id", ""), Json.str(m, "name", ""), Json.str(m, "role", "مشرف إنتاج"),
            Json.str(m, "phone", ""), Json.bool(m, "active", true));
    }

    static Map<String, Object> toMap(ProductModel p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId()); m.put("code", p.getCode()); m.put("name", p.getName());
        m.put("category", p.getCategory()); m.put("unit", p.getUnit()); m.put("active", p.isActive());
        return m;
    }

    static ProductModel fromProductMap(Map<String, Object> m) {
        return new ProductModel(Json.str(m, "id", ""), Json.str(m, "code", ""), Json.str(m, "name", ""),
            Json.str(m, "category", ""), Json.str(m, "unit", "قطعة"), Json.bool(m, "active", true));
    }

    static Map<String, Object> toMap(Warehouse w) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", w.getId()); m.put("name", w.getName()); m.put("location", w.getLocation());
        m.put("keeper", w.getKeeper()); m.put("active", w.isActive());
        return m;
    }

    static Warehouse fromWarehouseMap(Map<String, Object> m) {
        return new Warehouse(Json.str(m, "id", ""), Json.str(m, "name", ""), Json.str(m, "location", ""),
            Json.str(m, "keeper", ""), Json.bool(m, "active", true));
    }

    static Map<String, Object> toMap(ShiftDef sh) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", sh.getId()); m.put("name", sh.getName()); m.put("startTime", sh.getStartTime());
        m.put("endTime", sh.getEndTime()); m.put("color", sh.getColor()); m.put("active", sh.isActive());
        return m;
    }

    static ShiftDef fromShiftMap(Map<String, Object> m) {
        return new ShiftDef(Json.str(m, "id", ""), Json.str(m, "name", ""), Json.str(m, "startTime", "08:00"),
            Json.str(m, "endTime", "16:00"), Json.str(m, "color", "#6d191b"), Json.bool(m, "active", true));
    }

    static Map<String, Object> toMap(ProductionAudit a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("auditDate", a.getAuditDate());
        m.put("auditTime", a.getAuditTime());
        m.put("shiftId", a.getShiftId());
        m.put("shiftName", a.getShiftName());
        m.put("supervisorId", a.getSupervisorId());
        m.put("supervisorName", a.getSupervisorName());
        m.put("productId", a.getProductId());
        m.put("productCode", a.getProductCode());
        m.put("productName", a.getProductName());
        m.put("unit", a.getUnit());
        m.put("producedQty", a.getProducedQty());
        m.put("hasDispatch", a.isHasDispatch());
        m.put("warehouseId", a.getWarehouseId());
        m.put("warehouseName", a.getWarehouseName());
        m.put("dispatchedQty", a.getDispatchedQty());
        m.put("remainingQty", a.getRemainingQty());
        m.put("invoiceNumber", a.getInvoiceNumber());
        m.put("invoiceImagePath", a.getInvoiceImagePath());
        List<Map<String, Object>> dList = new ArrayList<>();
        for (DispatchInvoice d : a.getDispatches()) {
            Map<String, Object> dm = new LinkedHashMap<>();
            dm.put("warehouseId", d.getWarehouseId());
            dm.put("warehouseName", d.getWarehouseName());
            dm.put("qty", d.getQty());
            dm.put("invoiceNumber", d.getInvoiceNumber());
            dm.put("invoiceImagePath", d.getInvoiceImagePath());
            dList.add(dm);
        }
        m.put("dispatches", dList);
        m.put("notes", a.getNotes());
        m.put("createdAt", a.getCreatedAt());
        m.put("updatedAt", a.getUpdatedAt());
        m.put("customFields", a.getCustomFields());
        return m;
    }

    static ProductionAudit fromAuditMap(Map<String, Object> m) {
        ProductionAudit a = new ProductionAudit();
        a.setId(Json.str(m, "id", ""));
        a.setAuditDate(Json.str(m, "auditDate", ""));
        a.setAuditTime(Json.str(m, "auditTime", ""));
        a.setShiftId(Json.str(m, "shiftId", ""));
        a.setShiftName(Json.str(m, "shiftName", ""));
        a.setSupervisorId(Json.str(m, "supervisorId", ""));
        a.setSupervisorName(Json.str(m, "supervisorName", ""));
        a.setProductId(Json.str(m, "productId", ""));
        a.setProductCode(Json.str(m, "productCode", ""));
        a.setProductName(Json.str(m, "productName", ""));
        a.setUnit(Json.str(m, "unit", "قطعة"));
        a.setProducedQty(Json.integer(m, "producedQty", 0));
        a.setHasDispatch(Json.bool(m, "hasDispatch", false));
        a.setWarehouseId(Json.str(m, "warehouseId", ""));
        a.setWarehouseName(Json.str(m, "warehouseName", ""));
        a.setDispatchedQty(Json.integer(m, "dispatchedQty", 0));
        a.setInvoiceNumber(Json.str(m, "invoiceNumber", ""));
        a.setInvoiceImagePath(Json.str(m, "invoiceImagePath", ""));
        List<DispatchInvoice> dispatches = new ArrayList<>();
        for (Object dObj : Json.list(m.get("dispatches"))) {
            Map<String, Object> dm = Json.map(dObj);
            dispatches.add(new DispatchInvoice(
                Json.str(dm, "warehouseId", ""),
                Json.str(dm, "warehouseName", ""),
                Json.integer(dm, "qty", 0),
                Json.str(dm, "invoiceNumber", ""),
                Json.str(dm, "invoiceImagePath", "")
            ));
        }
        a.setDispatches(dispatches);
        a.setNotes(Json.str(m, "notes", ""));
        Map<String, String> cf = new LinkedHashMap<>();
        for (Map.Entry<String, Object> e : Json.map(m.get("customFields")).entrySet()) {
            cf.put(e.getKey(), e.getValue() == null ? "" : String.valueOf(e.getValue()));
        }
        a.setCustomFields(cf);
        return a;
    }

    static Map<String, Object> toMap(AuditSummary s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalAudits", s.getTotalAudits());
        m.put("totalProduced", s.getTotalProduced());
        m.put("totalDispatched", s.getTotalDispatched());
        m.put("totalRemaining", s.getTotalRemaining());
        m.put("dispatchCount", s.getDispatchCount());
        m.put("invoicesCount", s.getInvoicesCount());
        m.put("byProduct", groupList(s.getByProduct()));
        m.put("byWarehouse", groupList(s.getByWarehouse()));
        m.put("byShift", groupList(s.getByShift()));
        m.put("bySupervisor", groupList(s.getBySupervisor()));
        return m;
    }

    private static List<Map<String, Object>> groupList(List<AuditSummary.GroupRow> rows) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (AuditSummary.GroupRow r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("key", r.getKey());
            m.put("label", r.getLabel());
            m.put("count", r.getCount());
            m.put("produced", r.getProduced());
            m.put("dispatched", r.getDispatched());
            m.put("remaining", r.getRemaining());
            out.add(m);
        }
        return out;
    }
}
