package env.dal;

import env.shared.entities.DispatchInvoice;
import env.shared.entities.ProductionAudit;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** مستودع سجلات تدقيق الإنتاج والإخراج. */
public final class AuditRepository {
    private final DataPaths paths;

    public AuditRepository(DataPaths paths) {
        this.paths = paths;
    }

    public synchronized List<ProductionAudit> loadAll() {
        List<ProductionAudit> out = new ArrayList<>();
        if (!Files.exists(paths.auditsFile())) return out;
        for (Object item : Json.list(FileIO.readJson(paths.auditsFile()))) {
            Map<String, Object> m = Json.map(item);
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
            a.setCreatedAt(Json.str(m, "createdAt", ""));
            a.setUpdatedAt(Json.str(m, "updatedAt", ""));
            Map<String, String> cf = new LinkedHashMap<>();
            for (Map.Entry<String, Object> e : Json.map(m.get("customFields")).entrySet()) {
                cf.put(e.getKey(), e.getValue() == null ? "" : String.valueOf(e.getValue()));
            }
            a.setCustomFields(cf);
            out.add(a);
        }
        return out;
    }

    public synchronized void saveAll(List<ProductionAudit> items) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (ProductionAudit a : items) {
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
            out.add(m);
        }
        FileIO.writeJson(paths.auditsFile(), out);
    }
}
