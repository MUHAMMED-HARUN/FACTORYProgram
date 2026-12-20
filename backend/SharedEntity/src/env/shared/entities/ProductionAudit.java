package env.shared.entities;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * سجل تدقيق إنتاج المصنع:
 * يسجل اليوم والساعة وفترة الدوام والمشرف والموديل والكمية المنتجة
 * وحالة الإخراج إلى المستودع والكمية المصدّرة وصورة إثبات الفاتورة
 * مع حقول مخصصة ديناميكية قابلة للتوسيع.
 */
public class ProductionAudit {
    private String id = "";
    private String auditDate = "";      // YYYY-MM-DD
    private String auditTime = "";      // HH:mm
    private String shiftId = "";
    private String shiftName = "";
    private String supervisorId = "";
    private String supervisorName = "";
    private String productId = "";
    private String productCode = "";
    private String productName = "";
    private String unit = "قطعة";
    private int producedQty;
    private boolean hasDispatch;
    private String warehouseId = "";
    private String warehouseName = "";
    private int dispatchedQty;
    private String invoiceNumber = "";
    private String invoiceImagePath = ""; // relative URL path: images/invoices/YYYY-MM/xxx.jpg
    private List<DispatchInvoice> dispatches = new ArrayList<>();
    private String notes = "";
    private String createdAt = "";
    private String updatedAt = "";
    private Map<String, String> customFields = new LinkedHashMap<>();

    public int getRemainingQty() {
        return producedQty - (hasDispatch ? dispatchedQty : 0);
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id == null ? "" : id.trim(); }
    public String getAuditDate() { return auditDate; }
    public void setAuditDate(String auditDate) { this.auditDate = auditDate == null ? "" : auditDate.trim(); }
    public String getAuditTime() { return auditTime; }
    public void setAuditTime(String auditTime) { this.auditTime = auditTime == null ? "" : auditTime.trim(); }
    public String getShiftId() { return shiftId; }
    public void setShiftId(String shiftId) { this.shiftId = shiftId == null ? "" : shiftId.trim(); }
    public String getShiftName() { return shiftName; }
    public void setShiftName(String shiftName) { this.shiftName = shiftName == null ? "" : shiftName.trim(); }
    public String getSupervisorId() { return supervisorId; }
    public void setSupervisorId(String supervisorId) { this.supervisorId = supervisorId == null ? "" : supervisorId.trim(); }
    public String getSupervisorName() { return supervisorName; }
    public void setSupervisorName(String supervisorName) { this.supervisorName = supervisorName == null ? "" : supervisorName.trim(); }
    public String getProductId() { return productId; }
    public void setProductId(String productId) { this.productId = productId == null ? "" : productId.trim(); }
    public String getProductCode() { return productCode; }
    public void setProductCode(String productCode) { this.productCode = productCode == null ? "" : productCode.trim(); }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName == null ? "" : productName.trim(); }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit == null || unit.isBlank() ? "قطعة" : unit.trim(); }
    public int getProducedQty() { return producedQty; }
    public void setProducedQty(int producedQty) { this.producedQty = producedQty; }
    public boolean isHasDispatch() { return hasDispatch; }
    public void setHasDispatch(boolean hasDispatch) { this.hasDispatch = hasDispatch; }
    public String getWarehouseId() { return warehouseId; }
    public void setWarehouseId(String warehouseId) { this.warehouseId = warehouseId == null ? "" : warehouseId.trim(); }
    public String getWarehouseName() { return warehouseName; }
    public void setWarehouseName(String warehouseName) { this.warehouseName = warehouseName == null ? "" : warehouseName.trim(); }
    public int getDispatchedQty() { return dispatchedQty; }
    public void setDispatchedQty(int dispatchedQty) { this.dispatchedQty = dispatchedQty; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public void setInvoiceNumber(String invoiceNumber) { this.invoiceNumber = invoiceNumber == null ? "" : invoiceNumber.trim(); }
    public String getInvoiceImagePath() { return invoiceImagePath; }
    public void setInvoiceImagePath(String invoiceImagePath) { this.invoiceImagePath = invoiceImagePath == null ? "" : invoiceImagePath.trim(); }
    public List<DispatchInvoice> getDispatches() { return dispatches; }
    public void setDispatches(List<DispatchInvoice> dispatches) { this.dispatches = dispatches == null ? new ArrayList<>() : new ArrayList<>(dispatches); }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes == null ? "" : notes.trim(); }
    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt == null ? "" : createdAt.trim(); }
    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt == null ? "" : updatedAt.trim(); }
    public Map<String, String> getCustomFields() { return customFields; }
    public void setCustomFields(Map<String, String> customFields) { this.customFields = customFields == null ? new LinkedHashMap<>() : new LinkedHashMap<>(customFields); }
}
