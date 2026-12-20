package env.bal;

import env.dal.MasterDataRepository;
import env.shared.entities.ProductModel;
import env.shared.entities.ShiftDef;
import env.shared.entities.Supervisor;
import env.shared.entities.Warehouse;
import env.shared.exceptions.BusinessException;

import java.util.List;
import java.util.UUID;

/** إدارة البيانات الأساسية القابلة للتوسيع: المشرفين، الموديلات، المستودعات، فترات الدوام. */
public final class MasterDataService {
    private final MasterDataRepository repo;

    public MasterDataService(MasterDataRepository repo) {
        this.repo = repo;
    }

    // --- Supervisors ---
    public List<Supervisor> listSupervisors() { return repo.loadSupervisors(); }

    public Supervisor upsertSupervisor(Supervisor s) {
        if (s == null || s.getName().isBlank()) throw new BusinessException("اسم المشرف مطلوب.");
        List<Supervisor> list = repo.loadSupervisors();
        if (s.getId().isBlank()) s.setId("sup_" + shortId());
        replaceOrAdd(list, s, Supervisor::getId);
        repo.saveSupervisors(list);
        return s;
    }

    public boolean deleteSupervisor(String id) {
        List<Supervisor> list = repo.loadSupervisors();
        boolean removed = list.removeIf(x -> x.getId().equals(id));
        if (removed) repo.saveSupervisors(list);
        return removed;
    }

    // --- Products ---
    public List<ProductModel> listProducts() { return repo.loadProducts(); }

    public ProductModel upsertProduct(ProductModel p) {
        if (p == null || p.getName().isBlank()) throw new BusinessException("اسم المنتج مطلوب.");
        if (p.getCode().isBlank()) throw new BusinessException("رمز الموديل مطلوب (مثل: DCL 43).");
        List<ProductModel> list = repo.loadProducts();
        if (p.getId().isBlank()) p.setId("prd_" + shortId());
        replaceOrAdd(list, p, ProductModel::getId);
        repo.saveProducts(list);
        return p;
    }

    public boolean deleteProduct(String id) {
        List<ProductModel> list = repo.loadProducts();
        boolean removed = list.removeIf(x -> x.getId().equals(id));
        if (removed) repo.saveProducts(list);
        return removed;
    }

    // --- Warehouses ---
    public List<Warehouse> listWarehouses() { return repo.loadWarehouses(); }

    public Warehouse upsertWarehouse(Warehouse w) {
        if (w == null || w.getName().isBlank()) throw new BusinessException("اسم المستودع مطلوب.");
        List<Warehouse> list = repo.loadWarehouses();
        if (w.getId().isBlank()) w.setId("wh_" + shortId());
        replaceOrAdd(list, w, Warehouse::getId);
        repo.saveWarehouses(list);
        return w;
    }

    public boolean deleteWarehouse(String id) {
        List<Warehouse> list = repo.loadWarehouses();
        boolean removed = list.removeIf(x -> x.getId().equals(id));
        if (removed) repo.saveWarehouses(list);
        return removed;
    }

    // --- Shifts ---
    public List<ShiftDef> listShifts() { return repo.loadShifts(); }

    public ShiftDef upsertShift(ShiftDef sh) {
        if (sh == null || sh.getName().isBlank()) throw new BusinessException("اسم فترة الدوام مطلوب.");
        List<ShiftDef> list = repo.loadShifts();
        if (sh.getId().isBlank()) sh.setId("shf_" + shortId());
        replaceOrAdd(list, sh, ShiftDef::getId);
        repo.saveShifts(list);
        return sh;
    }

    public boolean deleteShift(String id) {
        List<ShiftDef> list = repo.loadShifts();
        boolean removed = list.removeIf(x -> x.getId().equals(id));
        if (removed) repo.saveShifts(list);
        return removed;
    }

    private static <T> void replaceOrAdd(List<T> list, T item, java.util.function.Function<T, String> idFn) {
        String id = idFn.apply(item);
        for (int i = 0; i < list.size(); i++) {
            if (idFn.apply(list.get(i)).equals(id)) {
                list.set(i, item);
                return;
            }
        }
        list.add(item);
    }

    private static String shortId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
