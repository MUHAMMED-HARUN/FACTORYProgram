package env.shared.entities;

/** فاتورة تصدير/إخراج واحدة ضمن سجل تدقيق الإنتاج. */
public class DispatchInvoice {
    private String warehouseId = "";
    private String warehouseName = "";
    private int qty;
    private String invoiceNumber = "";
    private String invoiceImagePath = "";

    public DispatchInvoice() { }

    public DispatchInvoice(String warehouseId, String warehouseName, int qty, String invoiceNumber, String invoiceImagePath) {
        this.warehouseId = warehouseId == null ? "" : warehouseId.trim();
        this.warehouseName = warehouseName == null ? "" : warehouseName.trim();
        this.qty = qty;
        this.invoiceNumber = invoiceNumber == null ? "" : invoiceNumber.trim();
        this.invoiceImagePath = invoiceImagePath == null ? "" : invoiceImagePath.trim();
    }

    public String getWarehouseId() { return warehouseId; }
    public void setWarehouseId(String warehouseId) { this.warehouseId = warehouseId == null ? "" : warehouseId.trim(); }
    public String getWarehouseName() { return warehouseName; }
    public void setWarehouseName(String warehouseName) { this.warehouseName = warehouseName == null ? "" : warehouseName.trim(); }
    public int getQty() { return qty; }
    public void setQty(int qty) { this.qty = qty; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public void setInvoiceNumber(String invoiceNumber) { this.invoiceNumber = invoiceNumber == null ? "" : invoiceNumber.trim(); }
    public String getInvoiceImagePath() { return invoiceImagePath; }
    public void setInvoiceImagePath(String invoiceImagePath) { this.invoiceImagePath = invoiceImagePath == null ? "" : invoiceImagePath.trim(); }
}
