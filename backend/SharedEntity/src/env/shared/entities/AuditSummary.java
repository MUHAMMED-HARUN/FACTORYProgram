package env.shared.entities;

import java.util.ArrayList;
import java.util.List;

/** ملخص لوحة المتابعة وتجميعات الإنتاج والإخراج. */
public class AuditSummary {
    private int totalAudits;
    private int totalProduced;
    private int totalDispatched;
    private int totalRemaining;
    private int dispatchCount;
    private int invoicesCount;
    private List<GroupRow> byProduct = new ArrayList<>();
    private List<GroupRow> byWarehouse = new ArrayList<>();
    private List<GroupRow> byShift = new ArrayList<>();
    private List<GroupRow> bySupervisor = new ArrayList<>();

    public static class GroupRow {
        private String key;
        private String label;
        private int count;
        private int produced;
        private int dispatched;

        public GroupRow(String key, String label) {
            this.key = key;
            this.label = label;
        }

        public String getKey() { return key; }
        public String getLabel() { return label; }
        public int getCount() { return count; }
        public int getProduced() { return produced; }
        public int getDispatched() { return dispatched; }
        public int getRemaining() { return produced - dispatched; }
        public void add(int p, int d) { count++; produced += p; dispatched += d; }
    }

    public int getTotalAudits() { return totalAudits; }
    public void setTotalAudits(int totalAudits) { this.totalAudits = totalAudits; }
    public int getTotalProduced() { return totalProduced; }
    public void setTotalProduced(int totalProduced) { this.totalProduced = totalProduced; }
    public int getTotalDispatched() { return totalDispatched; }
    public void setTotalDispatched(int totalDispatched) { this.totalDispatched = totalDispatched; }
    public int getTotalRemaining() { return totalRemaining; }
    public void setTotalRemaining(int totalRemaining) { this.totalRemaining = totalRemaining; }
    public int getDispatchCount() { return dispatchCount; }
    public void setDispatchCount(int dispatchCount) { this.dispatchCount = dispatchCount; }
    public int getInvoicesCount() { return invoicesCount; }
    public void setInvoicesCount(int invoicesCount) { this.invoicesCount = invoicesCount; }
    public List<GroupRow> getByProduct() { return byProduct; }
    public void setByProduct(List<GroupRow> byProduct) { this.byProduct = byProduct; }
    public List<GroupRow> getByWarehouse() { return byWarehouse; }
    public void setByWarehouse(List<GroupRow> byWarehouse) { this.byWarehouse = byWarehouse; }
    public List<GroupRow> getByShift() { return byShift; }
    public void setByShift(List<GroupRow> byShift) { this.byShift = byShift; }
    public List<GroupRow> getBySupervisor() { return bySupervisor; }
    public void setBySupervisor(List<GroupRow> bySupervisor) { this.bySupervisor = bySupervisor; }
}
